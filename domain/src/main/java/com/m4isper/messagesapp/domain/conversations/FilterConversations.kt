package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationSummary

/** Фильтрует диалоги по строке поиска с поддержкой операторов `от:`, `непрочитанные`, `после:`, `до:`. */
fun filterConversations(
    conversations: List<ConversationSummary>,
    query: String,
): List<ConversationSummary> {
    val parsed = parseSearchQuery(query)
    if (parsed.isEmpty) return conversations
    return conversations.filter(parsed::matchesConversation)
}
