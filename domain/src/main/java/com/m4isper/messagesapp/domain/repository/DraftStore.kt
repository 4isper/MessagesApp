package com.m4isper.messagesapp.domain.repository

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
}
