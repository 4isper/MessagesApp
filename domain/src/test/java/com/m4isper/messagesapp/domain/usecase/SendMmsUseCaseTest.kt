package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsSendOutcome
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MmsSender
import com.m4isper.messagesapp.domain.testing.TestSettingsStore
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SendMmsUseCaseTest {
    private val settings = TestSettingsStore()

    private class RecordingMmsSender(
        private val result: SendMessageResult = SendMessageResult.Queued(threadId = 7L),
    ) : MmsSender {
        var lastCall: Call? = null

        data class Call(
            val threadId: Long?,
            val addresses: List<String>,
            val body: String,
            val subject: String,
            val attachments: List<MmsAttachmentDraft>,
            val subscriptionId: Int?,
        )

        override suspend fun send(
            threadId: Long?,
            addresses: List<String>,
            body: String,
            subject: String,
            attachments: List<MmsAttachmentDraft>,
            subscriptionId: Int?,
        ): SendMessageResult {
            lastCall = Call(threadId, addresses, body, subject, attachments, subscriptionId)
            return result
        }

        override suspend fun resend(
            message: Message,
            subscriptionId: Int?,
        ): SendMessageResult = result

        override suspend fun dispatch(request: MmsSendRequest): Boolean = true

        override suspend fun completeSend(
            request: MmsSendRequest,
            resultCode: Int,
            systemRowUri: String?,
        ): MmsSendOutcome = MmsSendOutcome.SENT
    }

    private fun attachment(
        size: Int = 3,
        contentType: String = "image/jpeg",
    ) = MmsAttachmentDraft(contentType, "photo.jpg", ByteArray(size))

    @Test
    fun `empty text without attachments is rejected`() =
        runTest {
            val sender = RecordingMmsSender()
            val result =
                SendMmsUseCase(sender, settings)(
                    threadId = 1L,
                    addresses = listOf("+79990001122"),
                    body = "  ",
                    attachments = emptyList(),
                )
            assertEquals(SendMessageResult.Rejected(SendFailureReason.EMPTY_MESSAGE), result)
            assertNull(sender.lastCall)
        }

    @Test
    fun `empty text with attachment is allowed`() =
        runTest {
            val sender = RecordingMmsSender()
            val file = attachment()
            val result =
                SendMmsUseCase(sender, settings)(
                    threadId = 1L,
                    addresses = listOf("+79990001122"),
                    body = " ",
                    attachments = listOf(file),
                )
            assertEquals(SendMessageResult.Queued(7L), result)
            assertEquals("", sender.lastCall?.body)
            assertEquals(listOf(file), sender.lastCall?.attachments)
        }

    @Test
    fun `blank address is rejected`() =
        runTest {
            val sender = RecordingMmsSender()
            val result =
                SendMmsUseCase(sender, settings)(
                    threadId = null,
                    addresses = listOf(" "),
                    body = "Привет",
                    attachments = emptyList(),
                )
            assertEquals(SendMessageResult.Rejected(SendFailureReason.NO_RECIPIENT), result)
            assertNull(sender.lastCall)
        }

    @Test
    fun `oversized payload is rejected before reaching the sender`() =
        runTest {
            val sender = RecordingMmsSender()
            val huge = attachment(size = 1024 * 1024)
            val result =
                SendMmsUseCase(sender, settings)(
                    threadId = 1L,
                    addresses = listOf("+79990001122"),
                    body = "Ещё байт",
                    attachments = listOf(huge),
                )
            assertEquals(SendMessageResult.Rejected(SendFailureReason.TOO_LARGE), result)
            assertNull(sender.lastCall)
        }

    @Test
    fun `address and body are trimmed and chosen sim is passed`() =
        runTest {
            val sender = RecordingMmsSender()
            val file = attachment()
            SendMmsUseCase(sender, settings)(
                threadId = 7L,
                addresses = listOf(" +79990001122 ", "+79990002233", "", "+79990002233"),
                body = "  Привет  ",
                subject = "  Тема  ",
                attachments = listOf(file),
                subscriptionId = 5,
            )
            val call = requireNotNull(sender.lastCall)
            assertEquals(7L, call.threadId)
            assertEquals(listOf("+79990001122", "+79990002233"), call.addresses)
            assertEquals("Привет", call.body)
            assertEquals("Тема", call.subject)
            assertEquals(5, call.subscriptionId)
        }

    @Test
    fun `subject only mms is allowed and trimmed`() =
        runTest {
            val sender = RecordingMmsSender()
            val result =
                SendMmsUseCase(sender, settings)(
                    threadId = 7L,
                    addresses = listOf("+79990001122"),
                    body = "",
                    subject = "  Тема  ",
                    attachments = emptyList(),
                )
            assertEquals(SendMessageResult.Queued(7L), result)
            val call = requireNotNull(sender.lastCall)
            assertEquals("Тема", call.subject)
            assertEquals("", call.body)
            assertTrue(call.attachments.isEmpty())
        }

    @Test
    fun `enabled signature is appended to the mms body`() =
        runTest {
            settings.state.value =
                AppSettings(signatureEnabled = true, signatureText = "— Иван")
            val sender = RecordingMmsSender()
            SendMmsUseCase(sender, settings)(
                threadId = 7L,
                addresses = listOf("+79990001122"),
                body = "Привет",
                attachments = listOf(attachment()),
            )
            assertEquals("Привет\n— Иван", sender.lastCall?.body)
        }

    @Test
    fun `attachment-only mms with signature enabled sends signature as text`() =
        runTest {
            settings.state.value =
                AppSettings(signatureEnabled = true, signatureText = "— Иван")
            val sender = RecordingMmsSender()
            SendMmsUseCase(sender, settings)(
                threadId = 7L,
                addresses = listOf("+79990001122"),
                body = " ",
                attachments = listOf(attachment()),
            )
            assertEquals("— Иван", sender.lastCall?.body)
        }
}
