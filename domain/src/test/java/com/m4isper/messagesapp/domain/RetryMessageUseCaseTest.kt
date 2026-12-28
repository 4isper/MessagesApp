package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsSendOutcome
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.MmsSender
import com.m4isper.messagesapp.domain.usecase.RetryMessageUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class RetryMessageUseCaseTest {
    private class RecordingSender(
        private val result: SendMessageResult = SendMessageResult.Queued(threadId = 1L),
    ) : MessageSender {
        var resent: Message? = null
        var resentSubscriptionId: Int? = null

        override suspend fun send(
            threadId: Long?,
            address: String,
            body: String,
            subscriptionId: Int?,
        ): SendMessageResult = result

        override suspend fun resend(
            message: Message,
            subscriptionId: Int?,
        ): SendMessageResult {
            resent = message
            resentSubscriptionId = subscriptionId
            return result
        }
    }

    private class RecordingMmsSender(
        private val result: SendMessageResult = SendMessageResult.Queued(threadId = 1L),
    ) : MmsSender {
        var resent: Message? = null
        var resentSubscriptionId: Int? = null

        override suspend fun send(
            threadId: Long?,
            addresses: List<String>,
            body: String,
            subject: String,
            attachments: List<MmsAttachmentDraft>,
            subscriptionId: Int?,
        ): SendMessageResult = result

        override suspend fun resend(
            message: Message,
            subscriptionId: Int?,
        ): SendMessageResult {
            resent = message
            resentSubscriptionId = subscriptionId
            return result
        }

        override suspend fun dispatch(request: MmsSendRequest): Boolean = true

        override suspend fun completeSend(
            request: MmsSendRequest,
            resultCode: Int,
            systemRowUri: String?,
        ): MmsSendOutcome = MmsSendOutcome.SENT
    }

    private fun message(
        status: MessageStatus = MessageStatus.FAILED,
        direction: MessageDirection = MessageDirection.OUTGOING,
        address: String = "+79990001122",
        isMms: Boolean = false,
    ) = Message(
        id = 10L,
        threadId = 1L,
        address = address,
        body = "Привет",
        timestampMillis = 1_000L,
        direction = direction,
        status = status,
        isRead = true,
        isMms = isMms,
    )

    @Test
    fun `failed outgoing sms is resent`() =
        runTest {
            val sender = RecordingSender()
            val mmsSender = RecordingMmsSender()
            val result = RetryMessageUseCase(sender, mmsSender)(message())
            assertEquals(SendMessageResult.Queued(threadId = 1L), result)
            assertEquals(10L, sender.resent?.id)
        }

    @Test
    fun `retry passes chosen sim to the sender`() =
        runTest {
            val sender = RecordingSender()
            val mmsSender = RecordingMmsSender()
            RetryMessageUseCase(sender, mmsSender)(message(), subscriptionId = 3)
            assertEquals(3, sender.resentSubscriptionId)
        }

    @Test
    fun `incoming message is not resent`() =
        runTest {
            val sender = RecordingSender()
            val mmsSender = RecordingMmsSender()
            val result = RetryMessageUseCase(sender, mmsSender)(message(direction = MessageDirection.INCOMING))
            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            assertNull(sender.resent)
        }

    @Test
    fun `already sent message is not resent`() =
        runTest {
            val sender = RecordingSender()
            val mmsSender = RecordingMmsSender()
            val result = RetryMessageUseCase(sender, mmsSender)(message(status = MessageStatus.SENT))
            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            assertNull(sender.resent)
        }

    @Test
    fun `failed mms is resent through mms sender`() =
        runTest {
            val sender = RecordingSender()
            val mmsSender = RecordingMmsSender()
            val result = RetryMessageUseCase(sender, mmsSender)(message(isMms = true), subscriptionId = 3)
            assertEquals(SendMessageResult.Queued(threadId = 1L), result)
            assertNull(sender.resent)
            assertEquals(10L, mmsSender.resent?.id)
            assertEquals(3, mmsSender.resentSubscriptionId)
        }

    @Test
    fun `incoming mms is not resent`() =
        runTest {
            val sender = RecordingSender()
            val mmsSender = RecordingMmsSender()
            val result =
                RetryMessageUseCase(sender, mmsSender)(
                    message(isMms = true, direction = MessageDirection.INCOMING),
                )
            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            assertNull(mmsSender.resent)
        }

    @Test
    fun `failed message without address is rejected`() =
        runTest {
            val sender = RecordingSender()
            val mmsSender = RecordingMmsSender()
            val result = RetryMessageUseCase(sender, mmsSender)(message(address = " "))
            assertEquals(SendMessageResult.Rejected(SendFailureReason.NO_RECIPIENT), result)
            assertNull(sender.resent)
        }
}
