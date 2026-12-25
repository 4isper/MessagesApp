package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.MessageSignature
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.SettingsStore
import kotlinx.coroutines.flow.first

/** Отправка SMS: проверяет текст и адрес, дописывает подпись из настроек. */
class SendMessageUseCase(
    private val sender: MessageSender,
    private val settings: SettingsStore,
) {
    suspend operator fun invoke(
        threadId: Long?,
        address: String,
        body: String,
        subscriptionId: Int? = null,
    ): SendMessageResult {
        val text = body.trim()
        return when {
            text.isEmpty() -> SendMessageResult.Rejected(SendFailureReason.EMPTY_MESSAGE)
            address.isBlank() -> SendMessageResult.Rejected(SendFailureReason.NO_RECIPIENT)
            else ->
                sender.send(
                    threadId = threadId,
                    address = address.trim(),
                    body = signed(text),
                    subscriptionId = subscriptionId,
                )
        }
    }

    private suspend fun signed(text: String): String {
        val current = settings.observeSettings().first()
        return if (current.signatureEnabled) {
            MessageSignature.apply(text, current.signatureText)
        } else {
            text
        }
    }
}
