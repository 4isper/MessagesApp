package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ConversationFlags
import kotlinx.coroutines.flow.Flow

/** Закреплённые, беззвучные и настроенные по звуку/вибрации диалоги: хранятся локально. */
interface ConversationFlagsStore {
    fun observeFlags(): Flow<ConversationFlags>

    suspend fun setPinned(
        threadId: Long,
        pinned: Boolean,
    )

    suspend fun setMuted(
        threadId: Long,
        muted: Boolean,
    )

    /** Свой звук уведомлений диалога; `null` возвращает звук по умолчанию. */
    suspend fun setSoundUri(
        threadId: Long,
        uri: String?,
    )

    suspend fun setVibration(
        threadId: Long,
        enabled: Boolean,
    )
}
