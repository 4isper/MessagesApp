package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

class SetConversationMutedUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        muted: Boolean,
    ) = store.setMuted(threadId, muted)
}
