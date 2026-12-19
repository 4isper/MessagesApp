package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.Message
import kotlinx.coroutines.flow.Flow

interface MessageRepository {
    /** Сообщения диалога по возрастанию времени; поток обновляется при изменении провайдера. */
    fun observeMessages(threadId: Long): Flow<List<Message>>

    /** Удаляет сообщение из провайдера; false, если удалить не позволили права. */
    suspend fun deleteMessage(message: Message): Boolean
}
