package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary

/**
 * Раскладывает диалоги по разделам: заблокированные номера важнее спама,
 * спам важнее архива, поэтому такой диалог не попадает ни в обычные, ни в архив.
 */
fun groupConversations(
    conversations: List<ConversationSummary>,
    archivedThreadIds: Set<Long>,
    blockedAddresses: Set<String>,
    flags: ConversationFlags = ConversationFlags(),
    spamAddresses: Set<String> = emptySet(),
): ConversationList {
    val flagged =
        conversations.map { conversation ->
            conversation.copy(
                pinned = flags.isPinned(conversation.threadId),
                muted = flags.isMuted(conversation.threadId),
            )
        }
    val (blocked, rest) = flagged.partition { isConversationBlocked(it, blockedAddresses) }
    val (spam, regular) = rest.partition { isConversationSpam(it, spamAddresses) }
    val (archived, active) = regular.partition { it.threadId in archivedThreadIds }
    // Закреплённые наверху; среди равных сохраняется порядок по дате от провайдера.
    return ConversationList(
        active = active.sortedByDescending { it.pinned },
        archived = archived,
        blocked = blocked,
        spam = spam,
    )
}

/** Диалог в спаме, если хотя бы один его участник есть в списке адресов спама. */
fun isConversationSpam(
    conversation: ConversationSummary,
    spamAddresses: Set<String>,
): Boolean =
    conversation.participants.any { participant ->
        spamAddresses.any { spam -> sameAddress(spam, participant.address) }
    }

/** Диалог заблокирован, если хотя бы один его участник есть в списке блокировки. */
fun isConversationBlocked(
    conversation: ConversationSummary,
    blockedAddresses: Set<String>,
): Boolean =
    conversation.participants.any { participant ->
        blockedAddresses.any { blocked -> sameAddress(blocked, participant.address) }
    }
