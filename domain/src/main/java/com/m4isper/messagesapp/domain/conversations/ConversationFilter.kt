package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationSummary

/** Быстрые фильтры списка диалогов: все, непрочитанные, контакты и коды подтверждения. */
enum class ConversationFilter {
    ALL,
    UNREAD,
    CONTACTS,
    OTP,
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
        ConversationFilter.OTP ->
            conversations.filter { conversation -> extractOtpCode(conversation.snippet) != null }
    }
