package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

/** Скрывает или показывает текст уведомлений конкретного диалога в шторке. */
class SetConversationHidePreviewUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        hidden: Boolean,
    ) = store.setHidePreview(threadId, hidden)
}
