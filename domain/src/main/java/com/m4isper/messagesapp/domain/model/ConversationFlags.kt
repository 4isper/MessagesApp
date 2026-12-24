package com.m4isper.messagesapp.domain.model

/** Локальные флаги диалога: закреплён, без звука, свой звук и вибрация уведомлений. */
data class ConversationFlags(
    val pinnedThreadIds: Set<Long> = emptySet(),
    val mutedThreadIds: Set<Long> = emptySet(),
    /** URI звука уведомлений диалога; отсутствие — звук канала по умолчанию. */
    val soundUris: Map<Long, String> = emptyMap(),
    /** Диалоги с выключенной вибрацией уведомлений. */
    val vibrationOffThreadIds: Set<Long> = emptySet(),
) {
    fun isPinned(threadId: Long): Boolean = threadId in pinnedThreadIds

    fun isMuted(threadId: Long): Boolean = threadId in mutedThreadIds

    fun soundUri(threadId: Long): String? = soundUris[threadId]

    fun isVibrationOff(threadId: Long): Boolean = threadId in vibrationOffThreadIds
}
