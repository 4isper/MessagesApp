package com.m4isper.messagesapp.data.sms

import android.net.Uri
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.WriteCall
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.MessageStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SmsWriterDataSourceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val writer = SmsWriterDataSource(context)

    @Test
    fun `mark thread read updates sms and mms rows`() {
        provider.onUpdate = { 2 }

        assertTrue(writer.markThreadRead(7L))

        assertEquals(listOf("content://sms", "content://mms"), provider.updates.map { it.uri.toString() })
        provider.updates.forEach { call ->
            assertEquals("thread_id = ? AND read = 0", call.selection)
            assertEquals(listOf("7"), call.selectionArgs)
            assertEquals(1, call.values?.getAsInteger(SmsColumns.READ))
            assertEquals(1, call.values?.getAsInteger(SmsColumns.SEEN))
        }
    }

    @Test
    fun `mark thread read keeps updating mms when sms is not writable`() {
        provider.onUpdate = { call ->
            if (call.uri.toString() == "content://sms") throw SecurityException("denied")
            2
        }

        assertFalse(writer.markThreadRead(7L))

        assertEquals(listOf("content://mms"), provider.updates.map { it.uri.toString() })
    }

    @Test
    fun `insert outbox writes the row and resolves the thread id`() {
        val before = System.currentTimeMillis()
        provider.onInsert = { _, _ -> Uri.parse("content://sms/42") }
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms/42") cursorOf(mapOf(SmsColumns.THREAD_ID to 9L)) else null
        }

        val inserted = writer.insertOutbox(threadId = null, address = ADDRESS, body = "Привет")

        assertEquals(InsertedMessage(messageUri = Uri.parse("content://sms/42"), threadId = 9L), inserted)
        val insert = provider.inserts.single()
        assertEquals("content://sms", insert.uri.toString())
        val values = requireNotNull(insert.values)
        assertEquals(ADDRESS, values.getAsString(SmsColumns.ADDRESS))
        assertEquals("Привет", values.getAsString(SmsColumns.BODY))
        assertTrue(values.getAsLong(SmsColumns.DATE) >= before)
        assertEquals(1, values.getAsInteger(SmsColumns.READ))
        assertEquals(1, values.getAsInteger(SmsColumns.SEEN))
        assertEquals(SmsColumns.TYPE_OUTBOX, values.getAsInteger(SmsColumns.TYPE))
        assertFalse(values.containsKey(SmsColumns.THREAD_ID))
    }

    @Test
    fun `insert outbox keeps an explicit thread id`() {
        provider.onInsert = { _, _ -> Uri.parse("content://sms/43") }
        provider.onQuery = { cursorOf(mapOf(SmsColumns.THREAD_ID to 9L)) }

        writer.insertOutbox(threadId = 9L, address = ADDRESS, body = "Ответ")

        assertEquals(
            9L,
            provider.inserts
                .single()
                .values
                ?.getAsLong(SmsColumns.THREAD_ID),
        )

        provider.inserts.clear()
        writer.insertOutbox(threadId = 0L, address = ADDRESS, body = "Без ветки")
        assertFalse(requireNotNull(provider.inserts.single().values).containsKey(SmsColumns.THREAD_ID))
    }

    @Test
    fun `insert outbox fails when the provider returns no row or no thread`() {
        provider.onInsert = { _, _ -> null }
        assertThrows(IllegalStateException::class.java) {
            writer.insertOutbox(threadId = null, address = ADDRESS, body = "Привет")
        }

        provider.onInsert = { _, _ -> Uri.parse("content://sms/42") }
        provider.onQuery = { null }
        assertThrows(IllegalStateException::class.java) {
            writer.insertOutbox(threadId = null, address = ADDRESS, body = "Привет")
        }
    }

    @Test
    fun `update message status maps sent and failed results`() {
        val uri = Uri.parse("content://sms/42")

        writer.updateMessageStatus(uri, MessageStatus.SENT)
        writer.updateMessageStatus(uri, MessageStatus.FAILED)
        writer.updateMessageStatus(uri, MessageStatus.SENDING)

        assertEquals(2, provider.updates.size)
        assertEquals(uri, provider.updates[0].uri)
        assertEquals(SmsColumns.TYPE_SENT, provider.updates[0].values?.getAsInteger(SmsColumns.TYPE))
        assertEquals(SmsColumns.STATUS_NONE, provider.updates[0].values?.getAsInteger(SmsColumns.STATUS))
        assertEquals(SmsColumns.TYPE_FAILED, provider.updates[1].values?.getAsInteger(SmsColumns.TYPE))
        assertEquals(SmsColumns.STATUS_FAILED, provider.updates[1].values?.getAsInteger(SmsColumns.STATUS))
    }

    @Test
    fun `mark outbox resets the message or fails when the row is gone`() {
        provider.onUpdate = { 1 }

        val uri = writer.markOutbox(42L)

        assertEquals(Uri.parse("content://sms/42"), uri)
        val values = requireNotNull(provider.updates.single().values)
        assertEquals(SmsColumns.TYPE_OUTBOX, values.getAsInteger(SmsColumns.TYPE))
        assertEquals(SmsColumns.STATUS_PENDING, values.getAsInteger(SmsColumns.STATUS))

        provider.onUpdate = { 0 }
        assertThrows(IllegalStateException::class.java) { writer.markOutbox(99L) }
    }

    @Test
    fun `delete message uses sms or mms table`() {
        provider.onDelete = { 1 }

        assertTrue(writer.deleteMessage(5L, isMms = false))
        assertTrue(writer.deleteMessage(6L, isMms = true))

        assertEquals(listOf("content://sms/5", "content://mms/6"), provider.deletes.map { it.uri.toString() })
    }

    @Test
    fun `delete message reports forbidden delete`() {
        provider.onDelete = { throw SecurityException("denied") }

        assertFalse(writer.deleteMessage(5L, isMms = false))
    }

    @Test
    fun `delete thread removes thread, sms and mms rows`() {
        provider.onDelete = { 1 }

        assertTrue(writer.deleteThread(7L))

        assertEquals(
            listOf("content://mms-sms/conversations/7", "content://sms", "content://mms"),
            provider.deletes.map { it.uri.toString() },
        )
        assertNull(provider.deletes[0].selection)
        assertThreadDelete(provider.deletes[1])
        assertThreadDelete(provider.deletes[2])
    }

    @Test
    fun `delete thread tolerates missing mms but reports forbidden thread delete`() {
        provider.onDelete = { call ->
            if (call.uri.toString() == "content://mms") throw IllegalArgumentException("no mms table")
            1
        }

        assertTrue(writer.deleteThread(7L))
        assertEquals(
            listOf("content://mms-sms/conversations/7", "content://sms"),
            provider.deletes.map { it.uri.toString() },
        )

        provider.deletes.clear()
        provider.onDelete = { throw SecurityException("denied") }
        assertFalse(writer.deleteThread(7L))
        assertTrue(provider.deletes.isEmpty())
    }

    @Test
    fun `insert inbox stores unread message with subscription`() {
        provider.onInsert = { _, _ -> Uri.parse("content://sms/50") }
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms/50") cursorOf(mapOf(SmsColumns.THREAD_ID to 11L)) else null
        }

        assertEquals(11L, writer.insertInbox(ADDRESS, "Тело", 1_234L, subscriptionId = 2))

        val values = requireNotNull(provider.inserts.single().values)
        assertEquals(ADDRESS, values.getAsString(SmsColumns.ADDRESS))
        assertEquals("Тело", values.getAsString(SmsColumns.BODY))
        assertEquals(1_234L, values.getAsLong(SmsColumns.DATE))
        assertEquals(0, values.getAsInteger(SmsColumns.READ))
        assertEquals(0, values.getAsInteger(SmsColumns.SEEN))
        assertEquals(SmsColumns.TYPE_INBOX, values.getAsInteger(SmsColumns.TYPE))
        assertEquals(2, values.getAsInteger(SmsColumns.SUB_ID))
    }

    @Test
    fun `insert inbox omits missing subscription and tolerates failed insert`() {
        provider.onInsert = { _, _ -> Uri.parse("content://sms/51") }
        provider.onQuery = { cursorOf(mapOf(SmsColumns.THREAD_ID to 12L)) }

        assertEquals(12L, writer.insertInbox(ADDRESS, "Без sim", 1_234L, subscriptionId = null))
        assertFalse(requireNotNull(provider.inserts.single().values).containsKey(SmsColumns.SUB_ID))

        provider.inserts.clear()
        assertEquals(12L, writer.insertInbox(ADDRESS, "Минус sim", 1_234L, subscriptionId = -1))
        assertFalse(requireNotNull(provider.inserts.single().values).containsKey(SmsColumns.SUB_ID))

        provider.onInsert = { _, _ -> null }
        assertNull(writer.insertInbox(ADDRESS, "Потерялось", 1_234L, subscriptionId = 1))
    }

    private fun assertThreadDelete(call: WriteCall) {
        assertEquals("thread_id = ?", call.selection)
        assertEquals(listOf("7"), call.selectionArgs)
    }

    private companion object {
        const val ADDRESS = "+79990001122"
    }
}
