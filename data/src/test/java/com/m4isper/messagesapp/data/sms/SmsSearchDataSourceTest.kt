package com.m4isper.messagesapp.data.sms

import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SmsSearchDataSourceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms")
    private val source = SmsSearchDataSource(context)

    @Test
    fun `search returns hits newest first up to the limit and escapes like wildcards`() {
        provider.onQuery = {
            cursorOf(
                mapOf(
                    SmsColumns.ID to 7L,
                    SmsColumns.THREAD_ID to 3L,
                    SmsColumns.ADDRESS to "+79990001122",
                    SmsColumns.BODY to "Ваш код 1234",
                    SmsColumns.DATE to 200L,
                    SmsColumns.TYPE to SmsColumns.TYPE_INBOX,
                ),
                mapOf(
                    SmsColumns.ID to 8L,
                    SmsColumns.THREAD_ID to 4L,
                    SmsColumns.ADDRESS to "+79990003344",
                    SmsColumns.BODY to "Ещё код 1234",
                    SmsColumns.DATE to 100L,
                    SmsColumns.TYPE to SmsColumns.TYPE_INBOX,
                ),
            )
        }

        val hits = source.searchSms("100%_", limit = 1)

        assertEquals(1, hits.size)
        val call = provider.queries.single()
        assertTrue(call.selection.orEmpty().contains("LIKE"))
        assertEquals(listOf("%100\\%\\_%"), call.selectionArgs)
        assertEquals("sms-7", hits.single().messageKey)
        assertEquals(3L, hits.single().threadId)
        assertEquals("Ваш код 1234", hits.single().body)
    }

    @Test
    fun `backup export maps sms rows with direction and read state`() =
        runBlocking {
            provider.onQuery = {
                cursorOf(
                    mapOf(
                        SmsColumns.ADDRESS to "+79990001122",
                        SmsColumns.BODY to "Привет",
                        SmsColumns.DATE to 10L,
                        SmsColumns.TYPE to SmsColumns.TYPE_INBOX,
                        SmsColumns.READ to 0,
                    ),
                    mapOf(
                        SmsColumns.ADDRESS to "+79990001122",
                        SmsColumns.BODY to "Ответ",
                        SmsColumns.DATE to 20L,
                        SmsColumns.TYPE to SmsColumns.TYPE_SENT,
                        SmsColumns.READ to 1,
                    ),
                )
            }

            val backup = source.loadBackupMessages()

            assertEquals(2, backup.size)
            assertEquals(false, backup[0].outgoing)
            assertEquals(false, backup[0].read)
            assertEquals(true, backup[1].outgoing)
            assertEquals("Ответ", backup[1].body)
        }
}
