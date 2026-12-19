package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.groupConversations
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.repository.ArchiveStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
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
) {
    operator fun invoke(): Flow<ConversationList> =
        combine(
            conversations.observeConversations(),
            archiveStore.observeArchivedThreadIds(),
            blockStore.observeBlockedAddresses(),
        ) { all, archivedThreadIds, blockedAddresses ->
            groupConversations(
                conversations = all,
                archivedThreadIds = archivedThreadIds,
                blockedAddresses = blockedAddresses,
            )
        }
}
