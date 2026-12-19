package com.m4isper.messagesapp.domain.model

/** Локальные флаги диалога: закреплён наверху списка и без звука уведомлений. */
data class ConversationFlags(
    val pinnedThreadIds: Set<Long> = emptySet(),
    val mutedThreadIds: Set<Long> = emptySet(),
) {
    fun isPinned(threadId: Long): Boolean = threadId in pinnedThreadIds

    fun isMuted(threadId: Long): Boolean = threadId in mutedThreadIds
}
