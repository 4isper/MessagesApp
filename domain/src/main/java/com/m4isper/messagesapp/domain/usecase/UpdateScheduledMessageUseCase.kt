package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore

/** Правка текста и времени отложенного SMS до отправки; false — данные некорректны. */
class UpdateScheduledMessageUseCase(
    private val store: ScheduledMessageStore,
) {
    suspend operator fun invoke(message: ScheduledMessage): Boolean {
        val hasTarget = message.id.isNotEmpty() && message.address.isNotEmpty()
        val hasContent =
            (message.body.isNotBlank() || message.isMms) &&
                message.sendAtMillis > 0L &&
                message.attachments.all { attachment -> attachment.contentType.isNotBlank() }
        if (!hasTarget || !hasContent) return false
        store.add(message.copy(body = message.body.trim(), subject = message.subject.trim()))
        return true
    }
}
