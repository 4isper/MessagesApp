package com.m4isper.messagesapp.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Локальное хранилище недописанных сообщений: черновик переживает уход с экрана
 * и перезапуск приложения. Ключ — [com.m4isper.messagesapp.domain.conversations.draftKey].
 */
interface DraftStore {
    suspend fun load(key: String): String

    suspend fun save(
        key: String,
        text: String,
    )

    suspend fun clear(key: String)

    /** Все сохранённые черновики: список диалогов помечает ими строки без ожидания чата. */
    fun observeDrafts(): Flow<Map<String, String>>

    /** Удаляет черновики веток, которых нет в [existingThreadIds] (ключи-адреса не трогает). */
    suspend fun prune(existingThreadIds: Set<Long>)
}
