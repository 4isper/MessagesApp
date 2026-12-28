package com.m4isper.messagesapp.data.backup

import com.m4isper.messagesapp.domain.model.AutoBackup
import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsAutoBackupHistoryStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `history survives restart and keeps newest records first`() =
        runBlocking {
            val store = SharedPrefsAutoBackupHistoryStore(context)
            assertTrue(store.observeHistory().first().isEmpty())

            store.record(AutoBackupRecord("first.json", 1_000L, bytes = 10L))
            store.record(AutoBackupRecord("failed.json", 3_000L, bytes = 0L, success = false))
            store.record(AutoBackupRecord("second.json", 2_000L, bytes = 20L))

            val restored = SharedPrefsAutoBackupHistoryStore(context).observeHistory().first()

            assertEquals(listOf("failed.json", "second.json", "first.json"), restored.map { it.fileName })
            assertFalse(restored.first().success)
            assertEquals(20L, restored[1].bytes)
            assertTrue(restored.last().success)
        }

    @Test
    fun `history keeps only the newest limit records`() =
        runBlocking {
            val store = SharedPrefsAutoBackupHistoryStore(context)
            repeat(AutoBackup.HISTORY_LIMIT + 3) { index ->
                store.record(AutoBackupRecord("copy-$index.json", 1_000L + index))
            }

            val history = store.observeHistory().first()

            assertEquals(AutoBackup.HISTORY_LIMIT, history.size)
            assertEquals("copy-${AutoBackup.HISTORY_LIMIT + 2}.json", history.first().fileName)
            assertTrue(history.none { it.fileName == "copy-0.json" })
        }

    @Test
    fun `invalid stored entries are ignored`() =
        runBlocking {
            context
                .getSharedPreferences("auto_backup_history", 0)
                .edit()
                .putStringSet(
                    "records",
                    setOf(
                        "bad-entry",
                        "0|10|1|zero.json",
                        "5000|15|1|good.json",
                    ),
                ).commit()

            val history = SharedPrefsAutoBackupHistoryStore(context).observeHistory().first()

            assertEquals(listOf("good.json"), history.map { it.fileName })
            assertEquals(15L, history.single().bytes)
        }
}
