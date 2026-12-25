package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.AutoReply
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

/** Свой текст автоответа для одного чата; пустое значение возвращает глобальный текст. */
class SetConversationAutoReplyTextUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        text: String?,
    ) = store.setAutoReplyText(threadId, text?.trim()?.takeIf { it.isNotEmpty() }?.let(AutoReply::normalizeText))
}
