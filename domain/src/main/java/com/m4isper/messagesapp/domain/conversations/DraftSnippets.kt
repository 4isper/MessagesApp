package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationSummary

/**
 * Подмешивает сохранённый черновик в строки диалогов: список показывает
 * «Черновик: …» вместо последнего сообщения, пока текст не отправлен.
 */
fun List<ConversationSummary>.withDraftSnippets(drafts: Map<String, String>): List<ConversationSummary> {
    if (drafts.isEmpty()) return this
    return map { conversation ->
        val text = drafts[draftKey(conversation.threadId, conversation.primary?.address)]
        if (text.isNullOrBlank()) conversation else conversation.copy(draft = text)
    }
}
