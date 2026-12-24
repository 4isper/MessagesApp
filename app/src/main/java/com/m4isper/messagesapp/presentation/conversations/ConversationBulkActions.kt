package com.m4isper.messagesapp.presentation.conversations

import com.m4isper.messagesapp.domain.model.ConversationList

/**
 * Ветки обычного списка и архива, где есть непрочитанные: их закрывает «Прочитать все».
 * Спам, заблокированные, закрытые замком и отложенные сюда не входят.
 */
internal fun ConversationList.unreadThreadIds(): Set<Long> =
    (active + archived)
        .filter { conversation -> conversation.unreadCount > 0 }
        .map { conversation -> conversation.threadId }
        .toSet()
