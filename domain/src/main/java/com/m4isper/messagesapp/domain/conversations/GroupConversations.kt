package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary

/**
 * Раскладывает диалоги по разделам: заблокированные номера важнее архива,
 * поэтому диалог с заблокированным участником не попадает ни в обычные, ни в архив.
 */
fun groupConversations(
    conversations: List<ConversationSummary>,
    archivedThreadIds: Set<Long>,
    blockedAddresses: Set<String>,
): ConversationList {
    val (blocked, rest) = conversations.partition { isConversationBlocked(it, blockedAddresses) }
    val (archived, active) = rest.partition { it.threadId in archivedThreadIds }
    return ConversationList(active = active, archived = archived, blocked = blocked)
}

/** Диалог заблокирован, если хотя бы один его участник есть в списке блокировки. */
fun isConversationBlocked(
    conversation: ConversationSummary,
    blockedAddresses: Set<String>,
): Boolean =
    conversation.participants.any { participant ->
        blockedAddresses.any { blocked -> sameAddress(blocked, participant.address) }
    }
