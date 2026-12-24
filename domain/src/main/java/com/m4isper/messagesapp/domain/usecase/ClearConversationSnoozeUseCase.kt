package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

/** Возвращает отложенный чат в список досрочно. */
class ClearConversationSnoozeUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(threadId: Long) = store.clearSnooze(threadId)
}
