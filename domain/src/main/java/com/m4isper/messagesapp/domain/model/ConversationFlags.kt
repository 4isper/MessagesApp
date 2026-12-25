package com.m4isper.messagesapp.domain.model

/**
 * Локальные флаги диалога: закреплён, без звука, свой звук и вибрация уведомлений,
 * замок, отложен, автоответ выключен или со своим текстом, текст в уведомлениях скрыт.
 */
data class ConversationFlags(
    val pinnedThreadIds: Set<Long> = emptySet(),
    val mutedThreadIds: Set<Long> = emptySet(),
    /** Временный мьют: threadId → момент, когда звук вернётся автоматически. */
    val mutedUntilMillis: Map<Long, Long> = emptyMap(),
    /** URI звука уведомлений диалога; отсутствие — звук канала по умолчанию. */
    val soundUris: Map<Long, String> = emptyMap(),
    /** Диалоги с выключенной вибрацией уведомлений. */
    val vibrationOffThreadIds: Set<Long> = emptySet(),
    /** Диалоги под замком: скрыты из списка, пока не введён PIN или биометрия. */
    val lockedThreadIds: Set<Long> = emptySet(),
    /** Отложенные диалоги: threadId → момент, когда чат вернётся в список сам. */
    val snoozedUntilMillis: Map<Long, Long> = emptyMap(),
    /** Диалоги, в которых автоответ выключен, хотя глобально он включён. */
    val autoReplyOffThreadIds: Set<Long> = emptySet(),
    /** Диалоги, чей текст скрыт в уведомлениях, даже если глобально превью включены. */
    val hidePreviewThreadIds: Set<Long> = emptySet(),
    /** Свой текст автоответа для диалога; перекрывает глобальный. */
    val autoReplyTexts: Map<Long, String> = emptyMap(),
) {
    fun isPinned(threadId: Long): Boolean = threadId in pinnedThreadIds

    fun isMuted(
        threadId: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean = threadId in mutedThreadIds || (mutedUntilMillis[threadId] ?: 0L) > nowMillis

    fun soundUri(threadId: Long): String? = soundUris[threadId]

    fun isVibrationOff(threadId: Long): Boolean = threadId in vibrationOffThreadIds

    fun isLocked(threadId: Long): Boolean = threadId in lockedThreadIds

    fun isSnoozed(
        threadId: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean = (snoozedUntilMillis[threadId] ?: 0L) > nowMillis

    fun isAutoReplyOff(threadId: Long): Boolean = threadId in autoReplyOffThreadIds

    fun hidesPreview(threadId: Long): Boolean = threadId in hidePreviewThreadIds

    fun autoReplyText(threadId: Long): String? = autoReplyTexts[threadId]?.takeIf { it.isNotBlank() }
}
