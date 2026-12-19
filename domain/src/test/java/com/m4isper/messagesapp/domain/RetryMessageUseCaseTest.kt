package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MessageSender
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
            val result = RetryMessageUseCase(sender)(message())
            assertEquals(SendMessageResult.Queued(threadId = 1L), result)
            assertEquals(10L, sender.resent?.id)
        }

    @Test
    fun `retry passes chosen sim to the sender`() =
        runTest {
            val sender = RecordingSender()
            RetryMessageUseCase(sender)(message(), subscriptionId = 3)
            assertEquals(3, sender.resentSubscriptionId)
        }

    @Test
    fun `incoming message is not resent`() =
        runTest {
            val sender = RecordingSender()
            val result = RetryMessageUseCase(sender)(message(direction = MessageDirection.INCOMING))
            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            assertNull(sender.resent)
        }

    @Test
    fun `already sent message is not resent`() =
        runTest {
            val sender = RecordingSender()
            val result = RetryMessageUseCase(sender)(message(status = MessageStatus.SENT))
            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            assertNull(sender.resent)
        }

    @Test
    fun `mms is not resent yet`() =
        runTest {
            val sender = RecordingSender()
            val result = RetryMessageUseCase(sender)(message(isMms = true))
            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            assertNull(sender.resent)
        }

    @Test
    fun `failed message without address is rejected`() =
        runTest {
            val sender = RecordingSender()
            val result = RetryMessageUseCase(sender)(message(address = " "))
            assertEquals(SendMessageResult.Rejected(SendFailureReason.NO_RECIPIENT), result)
            assertNull(sender.resent)
        }
}
