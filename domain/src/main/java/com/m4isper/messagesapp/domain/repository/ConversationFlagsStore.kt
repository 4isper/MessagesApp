package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ConversationFlags
import kotlinx.coroutines.flow.Flow

/** Флаги диалогов: закрепление, звук, вибрация, замок, отложенность, автоответ и превью уведомлений. */
@Suppress("TooManyFunctions") // Осознанно: один стор на все локальные флаги диалогов.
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

    /** Прячет диалог из списка и уведомлений до [untilMillis]; после срока он возвращается сам. */
    suspend fun snoozeUntil(
        threadId: Long,
        untilMillis: Long,
    )

    /** Возвращает отложенный диалог в список досрочно. */
    suspend fun clearSnooze(threadId: Long)

    /** Включает или выключает автоответ в конкретном диалоге. */
    suspend fun setAutoReply(
        threadId: Long,
        enabled: Boolean,
    )

    /** Скрывает или снова показывает текст сообщений диалога в уведомлениях. */
    suspend fun setHidePreview(
        threadId: Long,
        hidden: Boolean,
    )

    /** Свой текст автоответа для диалога; `null` или пустая строка возвращают глобальный. */
    suspend fun setAutoReplyText(
        threadId: Long,
        text: String?,
    )

    /** Удаляет все локальные флаги веток, которых нет в [existingThreadIds]. */
    suspend fun prune(existingThreadIds: Set<Long>)
}
