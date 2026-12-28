package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore
import kotlinx.coroutines.flow.Flow

class ObserveScheduledMessagesUseCase(
    private val store: ScheduledMessageStore,
) {
    operator fun invoke(): Flow<List<ScheduledMessage>> = store.observeScheduledMessages()
}
