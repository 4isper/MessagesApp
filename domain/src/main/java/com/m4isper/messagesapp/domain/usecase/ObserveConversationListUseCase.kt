package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.groupConversations
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.repository.ArchiveStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.SpamStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

private data class ListSections(
    val conversations: List<ConversationSummary>,
    val archivedThreadIds: Set<Long>,
    val blockedAddresses: Set<String>,
    val flags: ConversationFlags,
    val spamAddresses: Set<String>,
)

/**
 * Список диалогов, разложенный по разделам: обычные, архив, спам, заблокированные,
 * закрытые замком и отложенные. Поток обновляется при изменении провайдера,
 * разделов и локального оформления чатов.
 */
class ObserveConversationListUseCase(
    private val conversations: ConversationRepository,
    private val archiveStore: ArchiveStore,
    private val blockStore: BlockStore,
    private val flagsStore: ConversationFlagsStore,
    private val spamStore: SpamStore,
    private val customizationStore: ConversationCustomizationStore? = null,
) {
    operator fun invoke(): Flow<ConversationList> {
        val sections =
            combine(
                conversations.observeConversations(),
                archiveStore.observeArchivedThreadIds(),
                blockStore.observeBlockedAddresses(),
                flagsStore.observeFlags(),
                spamStore.observeSpamAddresses(),
            ) { all, archivedThreadIds, blockedAddresses, flags, spamAddresses ->
                ListSections(all, archivedThreadIds, blockedAddresses, flags, spamAddresses)
            }
        val customizations = customizationStore?.observeCustomizations() ?: flowOf(emptyMap())
        return combine(sections, customizations) { data, custom ->
            groupConversations(
                conversations = data.conversations,
                archivedThreadIds = data.archivedThreadIds,
                blockedAddresses = data.blockedAddresses,
                flags = data.flags,
                spamAddresses = data.spamAddresses,
                customizations = custom,
            )
        }
    }

    /** Сбрасывает кэш списка у репозитория: например, после выдачи разрешений на SMS. */
    fun refresh() = conversations.invalidateConversations()

    /** Свежий снимок списка для виджетов, ярлыков и уведомлений сразу после изменения провайдера. */
    suspend fun loadFresh(): ConversationList {
        val sections =
            ListSections(
                conversations = conversations.loadConversationsSnapshot(),
                archivedThreadIds = archiveStore.observeArchivedThreadIds().first(),
                blockedAddresses = blockStore.observeBlockedAddresses().first(),
                flags = flagsStore.observeFlags().first(),
                spamAddresses = spamStore.observeSpamAddresses().first(),
            )
        val customizations = customizationStore?.observeCustomizations()?.first() ?: emptyMap()
        return groupConversations(
            conversations = sections.conversations,
            archivedThreadIds = sections.archivedThreadIds,
            blockedAddresses = sections.blockedAddresses,
            flags = sections.flags,
            spamAddresses = sections.spamAddresses,
            customizations = customizations,
        )
    }
}
