package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.MmsSender

/** Повторная отправка SMS или MMS, у которой не удалась предыдущая попытка. */
class RetryMessageUseCase(
    private val sender: MessageSender,
    private val mmsSender: MmsSender,
) {
    suspend operator fun invoke(
        message: Message,
        subscriptionId: Int? = null,
    ): SendMessageResult {
        val reason =
            when {
                message.direction != MessageDirection.OUTGOING -> SendFailureReason.FAILED
                message.status != MessageStatus.FAILED -> SendFailureReason.FAILED
                message.address.isBlank() -> SendFailureReason.NO_RECIPIENT
                else -> null
            }
        return when {
            reason != null -> SendMessageResult.Rejected(reason)
            message.isMms -> mmsSender.resend(message, subscriptionId)
            else -> sender.resend(message, subscriptionId)
        }
    }
}
