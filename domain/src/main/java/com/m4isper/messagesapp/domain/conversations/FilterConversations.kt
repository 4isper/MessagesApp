package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationSummary

/**
 * Поиск по списку диалогов: имя контакта, номер участника или текст
 * последнего сообщения. Пустой запрос возвращает список без изменений.
 */
fun filterConversations(
    conversations: List<ConversationSummary>,
    query: String,
): List<ConversationSummary> {
    val needle = query.trim()
    if (needle.isEmpty()) return conversations
    return conversations.filter { conversation ->
        conversation.participants.any { participant ->
            participant.label.contains(needle, ignoreCase = true) ||
                participant.address.contains(needle, ignoreCase = true)
        } ||
            conversation.snippet.contains(needle, ignoreCase = true)
    }
}
