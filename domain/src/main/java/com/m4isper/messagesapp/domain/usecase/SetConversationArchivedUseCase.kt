package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ArchiveStore

/** Архивирует диалог или возвращает его из архива. */
class SetConversationArchivedUseCase(
    private val archiveStore: ArchiveStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        archived: Boolean,
    ) = archiveStore.setArchived(threadId, archived)
}
