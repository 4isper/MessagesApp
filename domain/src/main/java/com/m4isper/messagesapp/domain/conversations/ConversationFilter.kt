package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationSummary

/** Умные фильтры списка диалогов: все, непрочитанные, контакты, сервисы и транзакции. */
enum class ConversationFilter {
    ALL,
    UNREAD,
    CONTACTS,
    SERVICES,
    TRANSACTIONS,
}

/** Применяет выбранный фильтр к списку диалогов, сохраняя порядок провайдера. */
fun applyConversationFilter(
    conversations: List<ConversationSummary>,
    filter: ConversationFilter,
): List<ConversationSummary> =
    when (filter) {
        ConversationFilter.ALL -> conversations
        ConversationFilter.UNREAD -> conversations.filter { conversation -> conversation.hasUnread }
        ConversationFilter.CONTACTS ->
            conversations.filter { conversation ->
                conversation.participants.any { participant -> participant.contactId != null }
            }
        ConversationFilter.SERVICES -> conversations.filter(::isServiceConversation)
        ConversationFilter.TRANSACTIONS -> conversations.filter(::isTransactionConversation)
    }
