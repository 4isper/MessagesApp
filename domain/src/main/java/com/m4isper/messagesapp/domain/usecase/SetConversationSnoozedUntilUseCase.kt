package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

/** Откладывает чат до указанного момента: он скрыт из списка и не уведомляет. */
class SetConversationSnoozedUntilUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        untilMillis: Long,
    ) = store.snoozeUntil(threadId, untilMillis)
}
