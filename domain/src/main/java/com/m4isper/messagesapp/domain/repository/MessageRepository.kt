package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.Message
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

interface MessageRepository {
    /** Сообщения диалога по возрастанию времени; поток обновляется при изменении провайдера. */
    fun observeMessages(threadId: Long): Flow<List<Message>>

    /**
     * Последние [limit] сообщений диалога по возрастанию времени. Для превью уведомления
     * не нужно читать и разбирать всю длинную историю ветки.
     */
    suspend fun loadRecentMessages(
        threadId: Long,
        limit: Int,
    ): List<Message> = observeMessages(threadId).first().takeLast(limit)

    /** Удаляет сообщение из провайдера; false, если удалить не позволили права. */
    suspend fun deleteMessage(message: Message): Boolean
}
