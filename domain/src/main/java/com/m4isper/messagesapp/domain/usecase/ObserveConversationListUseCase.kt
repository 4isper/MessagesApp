package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.groupConversations
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.repository.ArchiveStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.SpamStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Список диалогов, разложенный по разделам: обычные, архив и заблокированные.
 * Поток обновляется и при изменении провайдера, и при правке архива или блокировок.
 */
class ObserveConversationListUseCase(
    private val conversations: ConversationRepository,
    private val archiveStore: ArchiveStore,
    private val blockStore: BlockStore,
    private val flagsStore: ConversationFlagsStore,
    private val spamStore: SpamStore,
) {
    operator fun invoke(): Flow<ConversationList> =
        combine(
            conversations.observeConversations(),
            archiveStore.observeArchivedThreadIds(),
            blockStore.observeBlockedAddresses(),
            flagsStore.observeFlags(),
            spamStore.observeSpamAddresses(),
        ) { all, archivedThreadIds, blockedAddresses, flags, spamAddresses ->
            groupConversations(
                conversations = all,
                archivedThreadIds = archivedThreadIds,
                blockedAddresses = blockedAddresses,
                flags = flags,
                spamAddresses = spamAddresses,
            )
        }
}
