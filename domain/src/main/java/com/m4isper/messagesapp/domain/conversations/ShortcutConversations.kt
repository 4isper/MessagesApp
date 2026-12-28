package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationSummary

/**
 * Диалоги для динамических ярлыков на долгом нажатии иконки: сначала
 * непрочитанные, затем остальные в порядке списка (свежие сверху).
 * Больше [limit] ярлыков лаунчер всё равно не показывает.
 */
fun selectShortcutConversations(
    conversations: List<ConversationSummary>,
    limit: Int,
): List<ConversationSummary> {
    if (limit <= 0) return emptyList()
    val unread = conversations.filter { it.hasUnread }
    val read = conversations.filterNot { it.hasUnread }
    return (unread + read).take(limit)
}
