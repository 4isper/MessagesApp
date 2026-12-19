package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ConversationFlags
import kotlinx.coroutines.flow.Flow

/** Закреплённые и беззвучные диалоги: хранятся локально, рядом с архивом. */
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
}
