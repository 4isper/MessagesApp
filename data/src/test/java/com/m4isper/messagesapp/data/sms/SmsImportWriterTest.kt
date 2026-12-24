package com.m4isper.messagesapp.data.sms

import android.net.Uri
import android.provider.Telephony
import com.m4isper.messagesapp.data.mmslib.ContentType
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class SmsImportWriterTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val writer = SmsImportDataSource(context)
    private val imageOutput = ByteArrayOutputStream()
    private var partCounter = 9000

    private fun nextPartUri(): Uri {
        partCounter++
        return Uri.parse("content://mms/part/$partCounter")
    }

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
    fun `rejected inserts are counted as failed without stopping the batch`() {
        provider.onInsert = { _, values ->
            if (values?.getAsString(SmsColumns.BODY) == "denied") throw SecurityException("denied")
            Uri.parse("content://sms/1")
        }
        val messages =
            listOf(
                BackupMessage("+79990001122", "denied", 2L, outgoing = false, read = true),
                BackupMessage("+79990001122", "ok", 3L, outgoing = false, read = true),
            )

        val result = writer.importMessages(messages)

        assertEquals(1, result.imported)
        assertEquals(1, result.failed)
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

    @Test
    fun `incoming mms is restored with address text part and attachment bytes`() {
        stubMmsProvider()
        shadowOf(context.contentResolver).registerOutputStream(Uri.parse("content://mms/part/9002"), imageOutput)
        val message =
            BackupMessage(
                address = "+79990005566",
                body = "Тема\nТекст",
                timestampMillis = 1_700_000_000_000L,
                outgoing = false,
                read = true,
                isMms = true,
                attachments =
                    listOf(
                        BackupAttachment("image/jpeg", "photo.jpg", dataBase64 = "AQID"),
                        BackupAttachment("audio/amr", "", dataBase64 = null),
                    ),
            )

        val result = writer.importMessages(listOf(message))

        assertEquals(1, result.imported)
        assertEquals(0, result.failed)
        val main = insertsTo("content://mms").single()
        assertEquals(Telephony.Mms.MESSAGE_BOX_INBOX, main.getAsInteger(Telephony.Mms.MESSAGE_BOX))
        assertEquals(77L, main.getAsLong(Telephony.Mms.THREAD_ID))
        assertEquals(1_700_000_000L, main.getAsLong(Telephony.Mms.DATE))
        assertEquals(1, main.getAsInteger(Telephony.Mms.READ))
        assertEquals(1, main.getAsInteger(Telephony.Mms.SEEN))
        assertEquals(PduHeaders.MESSAGE_TYPE_RETRIEVE_CONF, main.getAsInteger(Telephony.Mms.MESSAGE_TYPE))
        assertEquals(ContentType.MMS_MULTIPART_RELATED, main.getAsString(Telephony.Mms.CONTENT_TYPE))
        assertEquals(0, main.getAsInteger(Telephony.Mms.TEXT_ONLY))
        assertEquals("Тема\nТекст".length + 3, main.getAsInteger(Telephony.Mms.MESSAGE_SIZE))

        val address = insertsTo("content://mms/501/addr").single()
        assertEquals("+79990005566", address.getAsString(Telephony.Mms.Addr.ADDRESS))
        assertEquals(PduHeaders.FROM, address.getAsInteger(Telephony.Mms.Addr.TYPE))

        val parts = insertsTo("content://mms/501/part")
        assertEquals(2, parts.size)
        assertEquals("text/plain", parts[0].getAsString(Telephony.Mms.Part.CONTENT_TYPE))
        assertEquals("Тема\nТекст", parts[0].getAsString(Telephony.Mms.Part.TEXT))
        assertEquals("image/jpeg", parts[1].getAsString(Telephony.Mms.Part.CONTENT_TYPE))
        assertEquals("photo.jpg", parts[1].getAsString(Telephony.Mms.Part.NAME))
        assertNull(parts[1].getAsString(Telephony.Mms.Part.TEXT))
        assertEquals(listOf<Byte>(1, 2, 3), imageOutput.toByteArray().toList())
    }

    @Test
    fun `outgoing mms without attachments goes to sent folder addressed to recipient`() {
        stubMmsProvider()
        val message =
            BackupMessage(
                address = "+79990005566",
                body = "Ответ",
                timestampMillis = 1_700_000_060_500L,
                outgoing = true,
                read = true,
                isMms = true,
            )

        val result = writer.importMessages(listOf(message))

        assertEquals(1, result.imported)
        val main = insertsTo("content://mms").single()
        assertEquals(Telephony.Mms.MESSAGE_BOX_SENT, main.getAsInteger(Telephony.Mms.MESSAGE_BOX))
        assertEquals(PduHeaders.MESSAGE_TYPE_SEND_REQ, main.getAsInteger(Telephony.Mms.MESSAGE_TYPE))
        assertEquals(1, main.getAsInteger(Telephony.Mms.TEXT_ONLY))
        val address = insertsTo("content://mms/501/addr").single()
        assertEquals(PduHeaders.TO, address.getAsInteger(Telephony.Mms.Addr.TYPE))
        assertEquals(1, insertsTo("content://mms/501/part").size)
    }

    @Test
    fun `failed mms part removes the started row and counts as failed`() {
        stubMmsProvider()
        provider.onInsert = { uri, _ ->
            when (uri.toString()) {
                "content://mms" -> Uri.parse("content://mms/501")
                "content://mms/501/addr" -> Uri.parse("content://mms/501/addr/1")
                "content://mms/501/part" -> null
                else -> null
            }
        }
        val message =
            BackupMessage("+79990005566", "Текст", 1_700_000_000_000L, outgoing = false, read = true, isMms = true)

        val result = writer.importMessages(listOf(message))

        assertEquals(0, result.imported)
        assertEquals(1, result.failed)
        assertEquals(listOf("content://mms/501"), provider.deletes.map { call -> call.uri.toString() })
    }

    @Test
    fun `existing mms row is skipped as duplicate`() {
        provider.onQuery = { call ->
            when {
                call.uri.toString() == "content://mms" ->
                    cursorOf(
                        mapOf(
                            SmsColumns.ID to 9L,
                            SmsColumns.DATE to 1_700_000_000L,
                            SmsColumns.MMS_MESSAGE_BOX to SmsColumns.MMS_BOX_INBOX,
                            SmsColumns.MMS_SUBJECT to "",
                        ),
                    )
                call.uri.toString() == "content://mms/part" ->
                    cursorOf(mapOf("mid" to 9L, "text" to "Тема\nТекст"))
                else -> null
            }
        }
        val message =
            BackupMessage(
                "+79990005566",
                "Тема\nТекст",
                1_700_000_000_000L,
                outgoing = false,
                read = true,
                isMms = true,
            )

        val result = writer.importMessages(listOf(message))

        assertEquals(0, result.imported)
        assertEquals(1, result.duplicates)
        assertEquals(0, result.failed)
        assertEquals(0, provider.inserts.size)
    }

    private fun stubMmsProvider() {
        provider.onQuery = { call ->
            if (call.uri.toString().startsWith("content://mms-sms/threadID")) {
                cursorOf(mapOf("_id" to 77L))
            } else {
                null
            }
        }
        provider.onInsert = { uri, _ ->
            when (uri.toString()) {
                "content://mms" -> Uri.parse("content://mms/501")
                "content://mms/501/addr" -> Uri.parse("content://mms/501/addr/1")
                "content://mms/501/part" -> nextPartUri()
                else -> null
            }
        }
    }

    private fun insertsTo(uri: String) =
        provider.inserts.filter { call -> call.uri.toString() == uri }.mapNotNull { call -> call.values }
}
