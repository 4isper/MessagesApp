package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.repository.MessageRepository
import kotlinx.coroutines.flow.Flow

class ObserveMessagesUseCase(
    private val repository: MessageRepository,
) {
    operator fun invoke(threadId: Long): Flow<List<Message>> = repository.observeMessages(threadId)

    /** Последние [limit] сообщений ветки: короткая история для превью уведомления. */
    suspend fun recent(
        threadId: Long,
        limit: Int,
    ): List<Message> = repository.loadRecentMessages(threadId, limit)
}
