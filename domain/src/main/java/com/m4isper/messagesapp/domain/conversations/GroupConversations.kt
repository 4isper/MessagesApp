package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationFlags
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
    flags: ConversationFlags = ConversationFlags(),
): ConversationList {
    val flagged =
        conversations.map { conversation ->
            conversation.copy(
                pinned = flags.isPinned(conversation.threadId),
                muted = flags.isMuted(conversation.threadId),
            )
        }
    val (blocked, rest) = flagged.partition { isConversationBlocked(it, blockedAddresses) }
    val (archived, active) = rest.partition { it.threadId in archivedThreadIds }
    // Закреплённые наверху; среди равных сохраняется порядок по дате от провайдера.
    return ConversationList(
        active = active.sortedByDescending { it.pinned },
        archived = archived,
        blocked = blocked,
    )
}

/** Диалог заблокирован, если хотя бы один его участник есть в списке блокировки. */
fun isConversationBlocked(
    conversation: ConversationSummary,
    blockedAddresses: Set<String>,
): Boolean =
    conversation.participants.any { participant ->
        blockedAddresses.any { blocked -> sameAddress(blocked, participant.address) }
    }
