package com.m4isper.messagesapp.data.sms

import android.net.Uri
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.BackupMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SmsImportWriterTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val writer = SmsImportDataSource(context)

    @Test
    fun `imports inbox and sent messages with timestamps and read flags`() {
        provider.onInsert = { _, _ -> Uri.parse("content://sms/1") }
        val messages =
            listOf(
                BackupMessage("+79990001122", "Входящее", 1_700_000_000_000L, outgoing = false, read = false),
                BackupMessage("+79990001122", "Исходящее", 1_700_000_060_000L, outgoing = true, read = true),
            )

        val result = writer.importMessages(messages)

        assertEquals(2, result.imported)
        assertEquals(0, result.duplicates)
        assertEquals(0, result.failed)
        val first = requireNotNull(provider.inserts[0].values)
        assertEquals("+79990001122", first.getAsString(SmsColumns.ADDRESS))
        assertEquals("Входящее", first.getAsString(SmsColumns.BODY))
        assertEquals(1_700_000_000_000L, first.getAsLong(SmsColumns.DATE))
        assertEquals(SmsColumns.TYPE_INBOX, first.getAsInteger(SmsColumns.TYPE))
        assertEquals(0, first.getAsInteger(SmsColumns.READ))
        assertEquals(0, first.getAsInteger(SmsColumns.SEEN))
        assertNull(first.getAsLong(SmsColumns.DATE_SENT))
        val second = requireNotNull(provider.inserts[1].values)
        assertEquals(SmsColumns.TYPE_SENT, second.getAsInteger(SmsColumns.TYPE))
        assertEquals(1, second.getAsInteger(SmsColumns.READ))
        assertEquals(1_700_000_060_000L, second.getAsLong(SmsColumns.DATE_SENT))
    }

    @Test
    fun `existing provider rows are skipped as duplicates`() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms") {
                cursorOf(
                    mapOf(
                        SmsColumns.ADDRESS to "+79990001122",
                        SmsColumns.DATE to 1_700_000_000_000L,
                        SmsColumns.BODY to "Уже есть",
                        SmsColumns.TYPE to SmsColumns.TYPE_INBOX,
                    ),
                )
            } else {
                null
            }
        }
        provider.onInsert = { _, _ -> Uri.parse("content://sms/1") }
        val messages =
            listOf(
                BackupMessage("+79990001122", "Уже есть", 1_700_000_000_000L, outgoing = false, read = true),
                BackupMessage("+79990001122", "Новое", 1_700_000_060_000L, outgoing = false, read = true),
            )

        val result = writer.importMessages(messages)

        assertEquals(1, result.imported)
        assertEquals(1, result.duplicates)
        assertEquals(1, provider.inserts.size)
        assertEquals(
            "Новое",
            provider.inserts
                .single()
                .values
                ?.getAsString(SmsColumns.BODY),
        )
    }

    @Test
    fun `mms and rejected inserts are counted as failed without stopping the batch`() {
        provider.onInsert = { _, values ->
            if (values?.getAsString(SmsColumns.BODY) == "denied") throw SecurityException("denied")
            Uri.parse("content://sms/1")
        }
        val messages =
            listOf(
                BackupMessage("+79990001122", "mms", 1L, outgoing = false, read = true, isMms = true),
                BackupMessage("+79990001122", "denied", 2L, outgoing = false, read = true),
                BackupMessage("+79990001122", "ok", 3L, outgoing = false, read = true),
            )

        val result = writer.importMessages(messages)

        assertEquals(1, result.imported)
        assertEquals(2, result.failed)
        assertEquals(0, result.duplicates)
    }

    @Test
    fun `unreadable provider for dedupe still allows inserting`() {
        provider.onQuery = { throw SecurityException("denied") }
        provider.onInsert = { _, _ -> Uri.parse("content://sms/1") }

        val result =
            writer.importMessages(
                listOf(BackupMessage("+79990001122", "Текст", 10L, outgoing = false, read = true)),
            )

        assertEquals(1, result.imported)
        assertEquals(0, result.failed)
    }
}
