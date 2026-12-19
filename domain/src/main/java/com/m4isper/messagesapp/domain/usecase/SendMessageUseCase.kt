package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MessageSender

class SendMessageUseCase(
    private val sender: MessageSender,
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
                    body = text,
                    subscriptionId = subscriptionId,
                )
        }
    }
}
