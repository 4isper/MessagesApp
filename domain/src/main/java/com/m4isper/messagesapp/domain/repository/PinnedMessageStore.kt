package com.m4isper.messagesapp.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Закреплённые сообщения в чатах: ключи `sms-<id>` / `mms-<id>` (как у
 * `Message.stableKey`), сначала самые свежие закреплённые. Хранятся локально.
 */
interface PinnedMessageStore {
    fun observePinnedKeys(): Flow<List<String>>

    suspend fun setPinned(
        key: String,
        pinned: Boolean,
    )

    companion object {
        /** Больше двадцати закреплённых сообщений не держим: старые вытесняются. */
        const val MAX_COUNT = 20
    }
}
