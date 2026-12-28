package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.util.ignoreFailure
import kotlinx.coroutines.flow.first

/**
 * Удаляет чат из провайдера. Перед удалением копия сообщений уходит в корзину
 * (если она подключена), чтобы чат можно было восстановить в течение 30 дней;
 * при отказе провайдера запись корзины откатывается.
 */
class DeleteConversationUseCase(
    private val repository: ConversationRepository,
    private val trash: TrashRepository? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(threadId: Long): Boolean {
        val savedId = saveToTrash(threadId)
        val deleted = repository.deleteConversation(threadId)
        if (deleted) {
            trash?.let { store -> ignoreFailure { store.prune(clock()) } }
        } else {
            savedId?.let { id -> ignoreFailure { trash?.remove(id) } }
        }
        return deleted
    }

    private suspend fun saveToTrash(threadId: Long): String? {
        val store = trash ?: return null
        val messages = runCatching { repository.loadMessagesForBackup(setOf(threadId)) }.getOrDefault(emptyList())
        val saved =
            if (messages.isEmpty()) {
                null
            } else {
                val title =
                    runCatching {
                        repository
                            .observeConversations()
                            .first()
                            .firstOrNull { it.threadId == threadId }
                            ?.title
                    }.getOrNull().orEmpty().ifBlank { messages.first().address }
                runCatching { store.save(title, messages, clock(), threadId) }.getOrNull()
            }
        return saved
    }
}
