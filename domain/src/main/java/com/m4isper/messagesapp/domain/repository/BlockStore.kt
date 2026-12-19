package com.m4isper.messagesapp.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Локальный список заблокированных номеров. Сообщения с них не показываются
 * в списке диалогов и не вызывают уведомлений.
 */
interface BlockStore {
    fun observeBlockedAddresses(): Flow<Set<String>>

    suspend fun block(address: String)

    suspend fun unblock(address: String)

    suspend fun isBlocked(address: String): Boolean

    /** Запрещённые слова: входящее с таким словом в тексте скрывается без уведомления. */
    fun observeBlockedKeywords(): Flow<Set<String>>

    suspend fun setBlockedKeywords(keywords: Set<String>)

    suspend fun isKeywordBlocked(body: String): Boolean
}
