package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore

class CancelScheduledMessageUseCase(
    private val store: ScheduledMessageStore,
) {
    suspend operator fun invoke(id: String) = store.remove(id)
}
