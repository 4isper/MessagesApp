package com.m4isper.messagesapp.data.scheduled

import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledAttachment
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
class SharedPrefsScheduledStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `scheduled messages survive a new store instance sorted by send time`() =
        runBlocking {
            val store = SharedPrefsScheduledStore(context)
            store.add(ScheduledMessage("late", "+79990001122", "Позже", sendAtMillis = 2_000L))
            store.add(
                ScheduledMessage(
                    id = "early",
                    address = "+79990003344",
                    body = "Раньше",
                    sendAtMillis = 1_000L,
                    subscriptionId = 2,
                    threadId = 7L,
                    repeat = RepeatRule.SELECTED_DAYS,
                    repeatDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                ),
            )

            val restored = SharedPrefsScheduledStore(context).observeScheduledMessages().first()

            assertEquals(listOf("early", "late"), restored.map { it.id })
            assertEquals(2, restored.first().subscriptionId)
            assertEquals(7L, restored.first().threadId)
            assertEquals(1_000L, restored.first().sendAtMillis)
            assertEquals(RepeatRule.SELECTED_DAYS, restored.first().repeat)
            assertEquals(
                setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                restored.first().repeatDays,
            )
            assertEquals(RepeatRule.NONE, restored.last().repeat)
            assertTrue(restored.last().repeatDays.isEmpty())
        }

    @Test
    fun `remove deletes only the requested scheduled message`() =
        runBlocking {
            val store = SharedPrefsScheduledStore(context)
            store.add(ScheduledMessage("a", "+79990001122", "Первое", 1_000L))
            store.add(ScheduledMessage("b", "+79990001122", "Второе", 2_000L))
            store.remove("a")
            val restored = SharedPrefsScheduledStore(context).observeScheduledMessages().first()
            assertEquals(listOf("b"), restored.map { it.id })
        }

    @Test
    fun `mms subject and attachments survive restart and files are deleted with the record`() =
        runBlocking {
            val dir = File(File(context.filesDir, "scheduled_mms"), "mms-1").apply { mkdirs() }
            val photo = File(dir, "0_photo.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val file = File(dir, "1_file.bin").apply { writeBytes(byteArrayOf(4)) }
            val message =
                ScheduledMessage(
                    id = "mms-1",
                    address = "+79990001122",
                    body = "",
                    sendAtMillis = 5_000L,
                    subject = "Тема",
                    attachments =
                        listOf(
                            ScheduledAttachment("image/jpeg", "photo.jpg", photo.absolutePath, sizeBytes = 3L),
                            ScheduledAttachment("application/octet-stream", "file.bin", file.absolutePath),
                        ),
                )

            SharedPrefsScheduledStore(context).add(message)
            val restored = SharedPrefsScheduledStore(context).observeScheduledMessages().first().single()

            assertEquals("Тема", restored.subject)
            assertTrue(restored.isMms)
            assertEquals(2, restored.attachments.size)
            assertEquals(photo.absolutePath, restored.attachments.first().filePath)
            assertEquals(3L, restored.attachments.first().sizeBytes)

            SharedPrefsScheduledStore(context).remove("mms-1")
            assertFalse(photo.exists())
            assertFalse(file.exists())
            assertFalse(dir.exists())
        }
}
