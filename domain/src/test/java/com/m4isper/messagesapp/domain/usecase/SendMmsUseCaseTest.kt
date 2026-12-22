package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsSendOutcome
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MmsSender
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SendMmsUseCaseTest {
    private class RecordingMmsSender(
        private val result: SendMessageResult = SendMessageResult.Queued(threadId = 7L),
    ) : MmsSender {
        var lastCall: Call? = null

        data class Call(
            val threadId: Long?,
            val address: String,
            val body: String,
            val attachments: List<MmsAttachmentDraft>,
            val subscriptionId: Int?,
        )

        override suspend fun send(
            threadId: Long?,
            address: String,
            body: String,
            attachments: List<MmsAttachmentDraft>,
            subscriptionId: Int?,
        ): SendMessageResult {
            lastCall = Call(threadId, address, body, attachments, subscriptionId)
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
                SendMmsUseCase(sender)(
                    threadId = 1L,
                    address = "+79990001122",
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
                SendMmsUseCase(sender)(
                    threadId = 1L,
                    address = "+79990001122",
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
                SendMmsUseCase(sender)(
                    threadId = null,
                    address = " ",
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
                SendMmsUseCase(sender)(
                    threadId = 1L,
                    address = "+79990001122",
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
            SendMmsUseCase(sender)(
                threadId = 7L,
                address = " +79990001122 ",
                body = "  Привет  ",
                attachments = listOf(file),
                subscriptionId = 5,
            )
            val call = requireNotNull(sender.lastCall)
            assertEquals(7L, call.threadId)
            assertEquals("+79990001122", call.address)
            assertEquals("Привет", call.body)
            assertEquals(5, call.subscriptionId)
        }
}
