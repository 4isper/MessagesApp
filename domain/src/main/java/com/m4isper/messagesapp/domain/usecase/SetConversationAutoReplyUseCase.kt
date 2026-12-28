package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

/** Включает или выключает автоответ в конкретном диалоге, не трогая глобальную настройку. */
class SetConversationAutoReplyUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        enabled: Boolean,
    ) = store.setAutoReply(threadId, enabled)
}
