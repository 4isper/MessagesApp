package com.m4isper.messagesapp.data.mms

import android.app.Activity
import android.content.ContentValues
import android.net.Uri
import android.provider.Telephony
import android.telephony.SmsManager
import com.m4isper.messagesapp.data.mmslib.pdu.CharacterSets
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.data.mmslib.pdu.PduParser
import com.m4isper.messagesapp.data.mmslib.pdu.SendReq
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsSendOutcome
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
class MmsSenderDataSourceTest {
    private class FakeDispatcher : MmsDispatcher {
        data class Call(
            val file: File,
            val request: MmsSendRequest,
            val bytes: ByteArray,
        )

        val calls = mutableListOf<Call>()
        var result = true

        override fun dispatch(
            file: File,
            request: MmsSendRequest,
        ): Boolean {
            calls += Call(file, request, file.readBytes())
            return result
        }
    }

    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val dispatcher = FakeDispatcher()
    private val sender = MmsSenderDataSource(context, MmsOutgoingComposer(context), dispatcher)
    private val partOutputs = mutableListOf<ByteArrayOutputStream>()
    private val boxes = mutableMapOf<Long, Int>()
    private val subjects = mutableMapOf<Long, String>()
    private val addresses = mutableMapOf<Long, List<Pair<String, Int>>>()
    private val parts = mutableMapOf<Long, List<Map<String, Any?>>>()
    private var partCounter = 9000
    private var mainInsertDenied = false
    private var partInsertFails = false

    @Before
    fun setUp() {
        provider.onInsert = { uri, _ ->
            when (uri.toString()) {
                "content://mms" ->
                    if (mainInsertDenied) {
                        throw SecurityException("not default sms app")
                    } else {
                        Uri.parse("content://mms/501")
                    }
                "content://mms/501/addr" -> Uri.parse("content://mms/501/addr/1")
                "content://mms/501/part" -> if (partInsertFails) null else nextPartUri()
                else -> null
            }
        }
        provider.onUpdate = { 1 }
        provider.onQuery = { call ->
            val text = call.uri.toString()
            when {
                text.startsWith("content://mms-sms/threadID") -> cursorOf(mapOf("_id" to 77L))
                text.matches(Regex("content://mms/\\d+")) -> rowQuery(text, call.projection)
                text.matches(Regex("content://mms/\\d+/addr")) -> addrQuery(text)
                text == "content://mms/part" -> partsQuery()
                else -> null
            }
        }
    }

    private fun nextPartUri(): Uri {
        partCounter++
        val uri = Uri.parse("content://mms/part/$partCounter")
        val output = ByteArrayOutputStream()
        partOutputs += output
        shadowOf(context.contentResolver).registerOutputStream(uri, output)
        return uri
    }

    private fun rowQuery(
        uri: String,
        projection: List<String>,
    ): android.database.Cursor? {
        val id = uri.substringAfterLast('/').toLong()
        return when {
            projection.contains("msg_box") -> boxes[id]?.let { cursorOf(mapOf("msg_box" to it)) }
            projection.contains("sub") -> subjects[id]?.let { cursorOf(mapOf("sub" to it)) }
            else -> null
        }
    }

    private fun addrQuery(uri: String): android.database.Cursor? {
        val id = uri.removePrefix("content://mms/").substringBefore('/').toLong()
        val rows = addresses[id].orEmpty()
        return rows.takeIf { it.isNotEmpty() }?.let { list ->
            cursorOf(*list.map { (address, type) -> mapOf("address" to address, "type" to type) }.toTypedArray())
        }
    }

    private fun partsQuery(): android.database.Cursor? {
        val rows = parts.values.flatten()
        return rows.takeIf { it.isNotEmpty() }?.let { cursorOf(*it.toTypedArray()) }
    }

    private fun mainRow(): ContentValues =
        requireNotNull(provider.inserts.first { it.uri.toString() == "content://mms" }.values)

    private fun insertsEndingWith(suffix: String): List<ContentValues> =
        provider.inserts
            .filter { call -> call.uri.toString().endsWith(suffix) }
            .mapNotNull { call -> call.values }

    private fun updatesTo(uri: String): List<ContentValues> =
        provider.updates
            .filter { call -> call.uri.toString() == uri }
            .mapNotNull { call -> call.values }

    private fun deletedUris(): List<String> = provider.deletes.map { call -> call.uri.toString() }

    private fun tempFile(): File =
        File(File(context.filesDir, "mms"), "test_${System.nanoTime()}.pdu").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
        }

    private fun imageAttachment() =
        MmsAttachmentDraft(
            contentType = "image/jpeg",
            fileName = MmsFixtures.IMAGE_NAME,
            data = MmsFixtures.IMAGE_BYTES,
        )

    private fun failedMmsMessage(
        id: Long = 502L,
        isMms: Boolean = true,
    ) = Message(
        id = id,
        threadId = 42L,
        address = MmsFixtures.RECIPIENT,
        body = "Привет",
        timestampMillis = 1L,
        direction = MessageDirection.OUTGOING,
        status = MessageStatus.FAILED,
        isRead = true,
        isMms = isMms,
    )

    private fun storedMmsParts() {
        boxes[502L] = Telephony.Mms.MESSAGE_BOX_FAILED
        subjects[502L] = "Тема MMS"
        addresses[502L] = listOf(MmsFixtures.RECIPIENT to PduHeaders.TO)
        parts[502L] =
            listOf(
                mapOf("_id" to 8000L, "ct" to "application/smil", "name" to "smil.xml", "text" to "<smil/>"),
                mapOf("_id" to 8001L, "ct" to "text/plain", "name" to "text.txt", "text" to "Привет"),
                mapOf("_id" to 8002L, "ct" to "image/jpeg", "name" to MmsFixtures.IMAGE_NAME, "text" to null),
            )
        shadowOf(context.contentResolver)
            .registerInputStream(
                Uri.parse("content://mms/part/8002"),
                ByteArrayInputStream(MmsFixtures.IMAGE_BYTES),
            )
    }

    @Test
    fun `fresh mms is stored in outbox and dispatched as send request`() =
        runTest {
            val result =
                sender.send(
                    threadId = 42L,
                    addresses = listOf(MmsFixtures.RECIPIENT),
                    body = MmsFixtures.TEXT,
                    subject = MmsFixtures.SUBJECT,
                    attachments = listOf(imageAttachment()),
                    subscriptionId = 5,
                )

            assertEquals(SendMessageResult.Queued(42L), result)
            val main = mainRow()
            assertEquals(Telephony.Mms.MESSAGE_BOX_OUTBOX, main.getAsInteger(Telephony.Mms.MESSAGE_BOX))
            assertEquals(42L, main.getAsLong(Telephony.Mms.THREAD_ID))
            assertEquals("application/vnd.wap.multipart.related", main.getAsString(Telephony.Mms.CONTENT_TYPE))
            assertEquals(MmsFixtures.SUBJECT, main.getAsString(Telephony.Mms.SUBJECT))
            assertEquals(CharacterSets.UTF_8, main.getAsInteger(Telephony.Mms.SUBJECT_CHARSET))
            assertEquals(PduHeaders.MESSAGE_TYPE_SEND_REQ, main.getAsInteger(Telephony.Mms.MESSAGE_TYPE))
            assertEquals(0, main.getAsInteger(Telephony.Mms.TEXT_ONLY))
            assertEquals(1, main.getAsInteger(Telephony.Mms.READ))
            assertEquals(1, main.getAsInteger(Telephony.Mms.SEEN))
            assertEquals(5, main.getAsInteger(Telephony.Mms.SUBSCRIPTION_ID))
            assertEquals(context.packageName, main.getAsString(Telephony.Mms.CREATOR))

            val address = insertsEndingWith("/addr").single()
            assertEquals(MmsFixtures.RECIPIENT, address.getAsString(Telephony.Mms.Addr.ADDRESS))
            assertEquals(PduHeaders.TO, address.getAsInteger(Telephony.Mms.Addr.TYPE))

            val partRows = insertsEndingWith("/part")
            assertEquals(3, partRows.size)
            assertEquals(
                listOf("application/smil", "text/plain", "image/jpeg"),
                partRows.map { row -> row.getAsString(Telephony.Mms.Part.CONTENT_TYPE) },
            )
            assertEquals(MmsFixtures.TEXT, partRows[1].getAsString(Telephony.Mms.Part.TEXT))
            assertEquals(MmsFixtures.IMAGE_NAME, partRows[2].getAsString(Telephony.Mms.Part.NAME))
            assertArrayEquals(MmsFixtures.IMAGE_BYTES, partOutputs.last().toByteArray())

            val call = dispatcher.calls.single()
            assertEquals(501L, call.request.mmsRowId)
            assertEquals(42L, call.request.threadId)
            assertEquals(MmsFixtures.RECIPIENT, call.request.address)
            assertEquals(5, call.request.subscriptionId)
            assertEquals(1, call.request.attempts)
            assertEquals(call.file.absolutePath, call.request.filePath)
            assertTrue(call.file.exists())
            val pdu = PduParser(call.bytes, true).parse() as SendReq
            assertEquals(listOf(MmsFixtures.RECIPIENT), pdu.to?.map { it.string })
            assertEquals(MmsFixtures.TEXT, String(requireNotNull(pdu.body?.getPart(1)?.data)))
        }

    @Test
    fun `new conversation resolves thread id through provider`() =
        runTest {
            val result =
                sender.send(
                    threadId = null,
                    addresses = listOf(MmsFixtures.SENDER),
                    body = "Привет",
                    subject = "",
                    attachments = emptyList(),
                    subscriptionId = null,
                )

            assertEquals(SendMessageResult.Queued(77L), result)
            assertEquals(77L, mainRow().getAsLong(Telephony.Mms.THREAD_ID))
            assertFalse(mainRow().containsKey(Telephony.Mms.SUBSCRIPTION_ID))
            val threadQuery = provider.queries.first { it.uri.toString().startsWith("content://mms-sms/threadID") }
            assertTrue(
                threadQuery.uri
                    .getQueryParameter("recipient")
                    .orEmpty()
                    .contains("9990001122"),
            )
        }

    @Test
    fun `outbox insert denied by provider reports not default sms app`() =
        runTest {
            mainInsertDenied = true

            val result =
                sender.send(42L, listOf(MmsFixtures.RECIPIENT), MmsFixtures.TEXT, "", listOf(imageAttachment()), null)

            assertEquals(SendMessageResult.Rejected(SendFailureReason.NOT_DEFAULT_SMS_APP), result)
            assertTrue(dispatcher.calls.isEmpty())
        }

    @Test
    fun `failed dispatch removes outbox row and temporary file`() =
        runTest {
            dispatcher.result = false

            val result =
                sender.send(42L, listOf(MmsFixtures.RECIPIENT), MmsFixtures.TEXT, "", listOf(imageAttachment()), null)

            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            assertTrue(deletedUris().contains("content://mms/501"))
            assertFalse(
                dispatcher.calls
                    .single()
                    .file
                    .exists(),
            )
        }

    @Test
    fun `failed part insert removes partially written outbox row`() =
        runTest {
            partInsertFails = true

            val result =
                sender.send(42L, listOf(MmsFixtures.RECIPIENT), MmsFixtures.TEXT, "", listOf(imageAttachment()), null)

            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            assertTrue(deletedUris().contains("content://mms/501"))
            assertTrue(dispatcher.calls.isEmpty())
        }

    @Test
    fun `group mms stores every recipient and dispatches one request to all`() =
        runTest {
            val second = "+79990008888"
            val result =
                sender.send(
                    threadId = 42L,
                    addresses = listOf(MmsFixtures.RECIPIENT, second, MmsFixtures.RECIPIENT),
                    body = "Всем привет",
                    subject = "Группа",
                    attachments = listOf(imageAttachment()),
                    subscriptionId = null,
                )

            assertEquals(SendMessageResult.Queued(42L), result)
            assertEquals("Группа", mainRow().getAsString(Telephony.Mms.SUBJECT))
            val addressRows = insertsEndingWith("/addr")
            assertEquals(
                listOf(MmsFixtures.RECIPIENT, second),
                addressRows.map { row -> row.getAsString(Telephony.Mms.Addr.ADDRESS) },
            )
            assertEquals(
                listOf(PduHeaders.TO, PduHeaders.TO),
                addressRows.map { row -> row.getAsInteger(Telephony.Mms.Addr.TYPE) },
            )
            val call = dispatcher.calls.single()
            assertEquals(MmsFixtures.RECIPIENT, call.request.address)
            val pdu = PduParser(call.bytes, true).parse() as SendReq
            assertEquals(listOf(MmsFixtures.RECIPIENT, second), pdu.to?.map { it.string })
            assertEquals("Группа", pdu.subject?.string)
        }

    @Test
    fun `failed group mms keeps every recipient on resend`() =
        runTest {
            storedMmsParts()
            val second = "+79990008888"
            addresses[502L] = listOf(MmsFixtures.RECIPIENT to PduHeaders.TO, second to PduHeaders.TO)

            val result = sender.resend(failedMmsMessage(), subscriptionId = null)

            assertEquals(SendMessageResult.Queued(42L), result)
            val pdu = PduParser(dispatcher.calls.single().bytes, true).parse() as SendReq
            assertEquals(listOf(MmsFixtures.RECIPIENT, second), pdu.to?.map { it.string })
        }

    @Test
    fun `failed mms is rebuilt from provider parts and moved back to outbox`() =
        runTest {
            storedMmsParts()

            val result = sender.resend(failedMmsMessage(), subscriptionId = 3)

            assertEquals(SendMessageResult.Queued(42L), result)
            val update = updatesTo("content://mms/502").single()
            assertEquals(Telephony.Mms.MESSAGE_BOX_OUTBOX, update.getAsInteger(Telephony.Mms.MESSAGE_BOX))
            val call = dispatcher.calls.single()
            assertEquals(502L, call.request.mmsRowId)
            assertEquals(42L, call.request.threadId)
            assertEquals(3, call.request.subscriptionId)
            assertEquals(1, call.request.attempts)
            val pdu = PduParser(call.bytes, true).parse() as SendReq
            assertEquals("Тема MMS", pdu.subject?.string)
            val body = requireNotNull(pdu.body)
            assertEquals(3, body.partsNum)
            assertEquals("Привет", String(requireNotNull(body.getPart(1)?.data)))
            assertArrayEquals(MmsFixtures.IMAGE_BYTES, body.getPart(2)?.data)
        }

    @Test
    fun `resend rejects non mms and missing rows`() =
        runTest {
            assertEquals(
                SendMessageResult.Rejected(SendFailureReason.FAILED),
                sender.resend(failedMmsMessage(isMms = false), subscriptionId = null),
            )
            assertEquals(
                SendMessageResult.Rejected(SendFailureReason.FAILED),
                sender.resend(failedMmsMessage(id = 999L), subscriptionId = null),
            )
            assertTrue(dispatcher.calls.isEmpty())
        }

    @Test
    fun `resend dispatch failure returns the row to failed`() =
        runTest {
            storedMmsParts()
            dispatcher.result = false

            val result = sender.resend(failedMmsMessage(), subscriptionId = null)

            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            val boxesAfter =
                updatesTo("content://mms/502").map { values ->
                    values.getAsInteger(Telephony.Mms.MESSAGE_BOX)
                }
            assertEquals(
                listOf(Telephony.Mms.MESSAGE_BOX_OUTBOX, Telephony.Mms.MESSAGE_BOX_FAILED),
                boxesAfter,
            )
            assertFalse(
                dispatcher.calls
                    .single()
                    .file
                    .exists(),
            )
        }

    @Test
    fun `complete send success deletes outbox row and keeps system sent row`() =
        runTest {
            val file = tempFile()
            val request = MmsSendRequest("req-1", file.absolutePath, 501L, 42L, MmsFixtures.RECIPIENT, null, 1)
            boxes[700L] = Telephony.Mms.MESSAGE_BOX_SENT

            val outcome = sender.completeSend(request, Activity.RESULT_OK, "content://mms/700")

            assertEquals(MmsSendOutcome.SENT, outcome)
            assertFalse(file.exists())
            assertTrue(deletedUris().contains("content://mms/501"))
            assertFalse(deletedUris().contains("content://mms/700"))
            assertTrue(updatesTo("content://mms/501").isEmpty())
        }

    @Test
    fun `complete send without system row marks own row sent`() =
        runTest {
            val file = tempFile()
            val request = MmsSendRequest("req-2", file.absolutePath, 501L, 42L, MmsFixtures.RECIPIENT, null, 1)

            val outcome = sender.completeSend(request, Activity.RESULT_OK, null)

            assertEquals(MmsSendOutcome.SENT, outcome)
            assertEquals(
                Telephony.Mms.MESSAGE_BOX_SENT,
                updatesTo("content://mms/501").single().getAsInteger(Telephony.Mms.MESSAGE_BOX),
            )
            assertFalse(file.exists())
            assertTrue(deletedUris().isEmpty())
        }

    @Test
    fun `permanent failure removes system row marks own row failed and deletes file`() =
        runTest {
            val file = tempFile()
            val request = MmsSendRequest("req-3", file.absolutePath, 501L, 42L, MmsFixtures.RECIPIENT, null, 1)
            boxes[700L] = Telephony.Mms.MESSAGE_BOX_FAILED

            val outcome = sender.completeSend(request, SmsManager.MMS_ERROR_INVALID_APN, "content://mms/700")

            assertEquals(MmsSendOutcome.FAILED, outcome)
            assertTrue(deletedUris().contains("content://mms/700"))
            assertEquals(
                Telephony.Mms.MESSAGE_BOX_FAILED,
                updatesTo("content://mms/501").single().getAsInteger(Telephony.Mms.MESSAGE_BOX),
            )
            assertFalse(file.exists())
        }

    @Test
    fun `retryable failure keeps outbox row and file until attempts are exhausted`() =
        runTest {
            val file = tempFile()
            val request = MmsSendRequest("req-4", file.absolutePath, 501L, 42L, MmsFixtures.RECIPIENT, null, 1)
            boxes[700L] = Telephony.Mms.MESSAGE_BOX_FAILED

            val retry = sender.completeSend(request, SmsManager.MMS_ERROR_RETRY, "content://mms/700")

            assertEquals(MmsSendOutcome.RETRY, retry)
            assertTrue(deletedUris().contains("content://mms/700"))
            assertTrue(updatesTo("content://mms/501").isEmpty())
            assertTrue(file.exists())

            val lastAttempt = request.copy(attempts = 3)
            val failed = sender.completeSend(lastAttempt, SmsManager.MMS_ERROR_RETRY, "content://mms/700")

            assertEquals(MmsSendOutcome.FAILED, failed)
            assertEquals(
                Telephony.Mms.MESSAGE_BOX_FAILED,
                updatesTo("content://mms/501").single().getAsInteger(Telephony.Mms.MESSAGE_BOX),
            )
            assertFalse(file.exists())
        }

    @Test
    fun `result ok with system failed row is treated as failure`() =
        runTest {
            val file = tempFile()
            val request = MmsSendRequest("req-5", file.absolutePath, 501L, 42L, MmsFixtures.RECIPIENT, null, 1)
            boxes[701L] = Telephony.Mms.MESSAGE_BOX_FAILED

            val outcome = sender.completeSend(request, Activity.RESULT_OK, "content://mms/701")

            assertEquals(MmsSendOutcome.FAILED, outcome)
            assertTrue(deletedUris().contains("content://mms/701"))
            assertEquals(
                Telephony.Mms.MESSAGE_BOX_FAILED,
                updatesTo("content://mms/501").single().getAsInteger(Telephony.Mms.MESSAGE_BOX),
            )
            assertFalse(file.exists())
        }

    @Test
    fun `dispatch retry sends saved pdu with incremented attempts`() =
        runTest {
            val file = tempFile()
            boxes[501L] = Telephony.Mms.MESSAGE_BOX_OUTBOX
            val request = MmsSendRequest("req-6", file.absolutePath, 501L, 42L, MmsFixtures.RECIPIENT, 5, 2)

            assertTrue(sender.dispatch(request))
            val call = dispatcher.calls.single()
            assertEquals(2, call.request.attempts)
            assertEquals(5, call.request.subscriptionId)
            assertEquals(file, call.file)
            assertTrue(updatesTo("content://mms/501").isEmpty())
        }

    @Test
    fun `dispatch retry with missing file or non outbox row fails the request`() =
        runTest {
            val missing = File(File(context.filesDir, "mms"), "missing.pdu")
            boxes[501L] = Telephony.Mms.MESSAGE_BOX_OUTBOX
            val request = MmsSendRequest("req-7", missing.absolutePath, 501L, 42L, MmsFixtures.RECIPIENT, null, 2)

            assertFalse(sender.dispatch(request))
            assertEquals(
                Telephony.Mms.MESSAGE_BOX_FAILED,
                updatesTo("content://mms/501").single().getAsInteger(Telephony.Mms.MESSAGE_BOX),
            )
            assertTrue(dispatcher.calls.isEmpty())

            val file = tempFile()
            boxes[501L] = Telephony.Mms.MESSAGE_BOX_FAILED
            val stale = request.copy(filePath = file.absolutePath)

            assertFalse(sender.dispatch(stale))
            assertFalse(file.exists())
            assertTrue(dispatcher.calls.isEmpty())
        }
}
