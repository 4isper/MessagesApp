package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

/** Задаёт свой звук уведомлений диалога (`null` — по умолчанию). */
class SetConversationSoundUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        uri: String?,
    ) = store.setSoundUri(threadId, uri)
}
