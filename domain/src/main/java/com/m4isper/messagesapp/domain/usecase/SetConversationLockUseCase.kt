package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

/** Ставит или снимает замок на отдельный диалог: закрытый чат прячется из списка. */
class SetConversationLockUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        locked: Boolean,
    ) = store.setLocked(threadId, locked)
}
