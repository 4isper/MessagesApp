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
}
