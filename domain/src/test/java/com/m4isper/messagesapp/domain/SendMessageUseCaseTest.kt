package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.testing.TestSettingsStore
import com.m4isper.messagesapp.domain.usecase.SendMessageUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SendMessageUseCaseTest {
    private val settings = TestSettingsStore()

    private class RecordingSender(
        private val result: SendMessageResult = SendMessageResult.Queued(threadId = 7L),
    ) : MessageSender {
        var lastCall: Triple<Long?, String, String>? = null
        var lastSubscriptionId: Int? = null

        override suspend fun send(
            threadId: Long?,
            address: String,
            body: String,
            subscriptionId: Int?,
        ): SendMessageResult {
            lastCall = Triple(threadId, address, body)
            lastSubscriptionId = subscriptionId
            return result
        }

        override suspend fun resend(
            message: Message,
            subscriptionId: Int?,
        ): SendMessageResult = result
    }

    @Test
    fun `blank body is rejected before reaching the sender`() =
        runTest {
            val sender = RecordingSender()
            val result = SendMessageUseCase(sender, settings)(threadId = 1L, address = "+79990001122", body = "   ")
            assertEquals(SendMessageResult.Rejected(SendFailureReason.EMPTY_MESSAGE), result)
            assertEquals(null, sender.lastCall)
        }

    @Test
    fun `blank address is rejected`() =
        runTest {
            val sender = RecordingSender()
            val result = SendMessageUseCase(sender, settings)(threadId = 1L, address = " ", body = "Привет")
            assertEquals(SendMessageResult.Rejected(SendFailureReason.NO_RECIPIENT), result)
            assertEquals(null, sender.lastCall)
        }

    @Test
    fun `body and address are trimmed before sending`() =
        runTest {
            val sender = RecordingSender()
            val result =
                SendMessageUseCase(sender, settings)(threadId = 7L, address = " +79990001122 ", body = "  Привет  ")
            assertEquals(SendMessageResult.Queued(threadId = 7L), result)
            assertEquals(Triple<Long?, String, String>(7L, "+79990001122", "Привет"), sender.lastCall)
        }

    @Test
    fun `new conversation passes null thread id`() =
        runTest {
            val sender = RecordingSender(SendMessageResult.Queued(threadId = 42L))
            val result =
                SendMessageUseCase(sender, settings)(threadId = null, address = "+79990001122", body = "Привет")
            assertEquals(SendMessageResult.Queued(threadId = 42L), result)
            assertEquals(null, sender.lastCall?.first)
        }

    @Test
    fun `chosen sim is passed to the sender`() =
        runTest {
            val sender = RecordingSender()
            SendMessageUseCase(
                sender,
                settings,
            )(threadId = 1L, address = "+79990001122", body = "Привет", subscriptionId = 2)
            assertEquals(2, sender.lastSubscriptionId)
        }

    @Test
    fun `sender rejection is passed through`() =
        runTest {
            val sender = RecordingSender(SendMessageResult.Rejected(SendFailureReason.NOT_DEFAULT_SMS_APP))
            val result = SendMessageUseCase(sender, settings)(threadId = 1L, address = "+79990001122", body = "Привет")
            assertEquals(SendMessageResult.Rejected(SendFailureReason.NOT_DEFAULT_SMS_APP), result)
        }

    @Test
    fun `enabled signature is appended on a new line`() =
        runTest {
            settings.state.value =
                AppSettings(signatureEnabled = true, signatureText = "— Иван")
            val sender = RecordingSender()
            SendMessageUseCase(sender, settings)(threadId = 7L, address = "+79990001122", body = "Привет")
            assertEquals("Привет\n— Иван", sender.lastCall?.third)
        }

    @Test
    fun `disabled signature leaves the message untouched`() =
        runTest {
            settings.state.value =
                AppSettings(signatureEnabled = false, signatureText = "— Иван")
            val sender = RecordingSender()
            SendMessageUseCase(sender, settings)(threadId = 7L, address = "+79990001122", body = "Привет")
            assertEquals("Привет", sender.lastCall?.third)
        }

    @Test
    fun `empty body is rejected even when signature is enabled`() =
        runTest {
            settings.state.value =
                AppSettings(signatureEnabled = true, signatureText = "— Иван")
            val sender = RecordingSender()
            val result = SendMessageUseCase(sender, settings)(threadId = 1L, address = "+79990001122", body = "  ")
            assertEquals(SendMessageResult.Rejected(SendFailureReason.EMPTY_MESSAGE), result)
            assertEquals(null, sender.lastCall)
        }
}
