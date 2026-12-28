package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore

class AddScheduledMessageUseCase(
    private val store: ScheduledMessageStore,
) {
    suspend operator fun invoke(message: ScheduledMessage) = store.add(message)
}
