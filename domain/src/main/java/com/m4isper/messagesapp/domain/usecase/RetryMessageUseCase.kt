package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MessageSender

/** Повторная отправка сообщения, у которого не удалась предыдущая попытка. */
class RetryMessageUseCase(
    private val sender: MessageSender,
) {
    suspend operator fun invoke(
        message: Message,
        subscriptionId: Int? = null,
    ): SendMessageResult {
        val reason =
            when {
                message.isMms || message.direction != MessageDirection.OUTGOING -> SendFailureReason.FAILED
                message.status != MessageStatus.FAILED -> SendFailureReason.FAILED
                message.address.isBlank() -> SendFailureReason.NO_RECIPIENT
                else -> null
            }
        return if (reason == null) {
            sender.resend(message, subscriptionId)
        } else {
            SendMessageResult.Rejected(reason)
        }
    }
}
