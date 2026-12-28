package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary

/**
 * Раскладывает диалоги по разделам: замок важнее всего — закрытый чат не попадает
 * ни в обычные, ни в архив, ни в спам, ни к заблокированным. Следом отложенные:
 * они ждут своего срока отдельно от всех разделов. Дальше заблокированные
 * номера важнее спама, спам важнее архива.
 */
@Suppress("LongParameterList") // Осознанно: группировка учитывает все локальные разделы и часы.
fun groupConversations(
    conversations: List<ConversationSummary>,
    archivedThreadIds: Set<Long>,
    blockedAddresses: Set<String>,
    flags: ConversationFlags = ConversationFlags(),
    spamAddresses: Set<String> = emptySet(),
    nowMillis: Long = System.currentTimeMillis(),
    customizations: Map<Long, ConversationCustomization> = emptyMap(),
): ConversationList {
    val flagged =
        conversations.map { conversation ->
            val custom = customizations[conversation.threadId]
            conversation.copy(
                pinned = flags.isPinned(conversation.threadId),
                muted = flags.isMuted(conversation.threadId, nowMillis),
                customTitle = custom?.title.orEmpty(),
                customNote = custom?.note.orEmpty(),
                customColor = custom?.colorIndex,
            )
        }
    val (locked, unlocked) = flagged.partition { flags.isLocked(it.threadId) }
    val (snoozed, visible) = unlocked.partition { flags.isSnoozed(it.threadId, nowMillis) }
    val (blocked, rest) = visible.partition { isConversationBlocked(it, blockedAddresses) }
    val (spam, regular) = rest.partition { isConversationSpam(it, spamAddresses) }
    val (archived, active) = regular.partition { it.threadId in archivedThreadIds }
    // Закреплённые наверху; среди равных сохраняется порядок по дате от провайдера.
    return ConversationList(
        active = active.sortedByDescending { it.pinned },
        archived = archived,
        blocked = blocked,
        spam = spam,
        locked = locked.sortedByDescending { it.pinned },
        snoozed = snoozed,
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
