package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ConversationFlags
import kotlinx.coroutines.flow.Flow

/** Закреплённые, беззвучные, настроенные по звуку/вибрации и закрытые замком диалоги: хранятся локально. */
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

    /** Временный мьют до [untilMillis]; постоянный беззвучный флаг снимается. */
    suspend fun muteUntil(
        threadId: Long,
        untilMillis: Long,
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

    suspend fun setLocked(
        threadId: Long,
        locked: Boolean,
    )

    /** Снимает замок со всех диалогов: без PIN защиты приложения закрытые чаты были бы недоступны. */
    suspend fun clearLocked()
}
