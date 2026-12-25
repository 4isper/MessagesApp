package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ChatFolderStore
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.DraftStore
import com.m4isper.messagesapp.domain.repository.SimChoiceStore
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.util.ignoreFailure
import kotlinx.coroutines.flow.first

/**
 * Чистит локальные данные давно удалённых чатов: флаги, оформление, черновики
 * и выбор SIM для веток, которых уже нет в провайдере и которые не ждут
 * восстановления из корзины. Если провайдер не прочитался (нет разрешения или
 * роли), исключение уходит вызывающему — ничего не удаляется.
 */
class PruneOrphanChatDataUseCase(
    private val conversations: ConversationRepository,
    private val flagsStore: ConversationFlagsStore,
    private val customizationStore: ConversationCustomizationStore,
    private val draftStore: DraftStore,
    private val simChoiceStore: SimChoiceStore,
    private val trash: TrashRepository? = null,
    private val chatFolderStore: ChatFolderStore? = null,
) {
    suspend operator fun invoke() {
        val keep = conversations.existingThreadIds() + trashThreadIds()
        ignoreFailure { flagsStore.prune(keep) }
        ignoreFailure { customizationStore.prune(keep) }
        ignoreFailure { draftStore.prune(keep) }
        ignoreFailure { simChoiceStore.prune(keep) }
        ignoreFailure { chatFolderStore?.prune(keep) }
    }

    private suspend fun trashThreadIds(): Set<Long> =
        runCatching {
            trash
                ?.observeEntries()
                ?.first()
                ?.mapNotNull { entry -> entry.sourceThreadId }
                ?.toSet()
        }.getOrNull()
            .orEmpty()
}
