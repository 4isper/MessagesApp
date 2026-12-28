package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

/** Беззвучный режим чата до указанного времени; после него звук возвращается сам. */
class SetConversationMutedUntilUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        untilMillis: Long,
    ) {
        store.muteUntil(threadId, untilMillis)
    }
}
