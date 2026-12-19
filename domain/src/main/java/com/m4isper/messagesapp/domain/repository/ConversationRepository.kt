package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ConversationSummary
import kotlinx.coroutines.flow.Flow

interface ConversationRepository {
    /** Диалоги, новые сверху; поток обновляется при изменении SMS/MMS в провайдере. */
    fun observeConversations(): Flow<List<ConversationSummary>>

    /** Помечает все сообщения диалога прочитанными. */
    suspend fun markRead(threadId: Long)

    /** Удаляет диалог вместе со всеми сообщениями; false, если удалить не позволили права. */
    suspend fun deleteConversation(threadId: Long): Boolean
}
