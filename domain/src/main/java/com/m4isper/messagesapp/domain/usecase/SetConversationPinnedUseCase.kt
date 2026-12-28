package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

class SetConversationPinnedUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        pinned: Boolean,
    ) = store.setPinned(threadId, pinned)
}
