package com.m4isper.messagesapp.data.flags

import android.content.Context
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Закреплённые и беззвучные диалоги в приватных SharedPreferences. */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsConversationFlagsStore(
    context: Context,
) : ConversationFlagsStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeFlags(): Flow<ConversationFlags> = state

    override suspend fun setPinned(
        threadId: Long,
        pinned: Boolean,
    ) {
        val current = state.value
        val next = if (pinned) current.pinnedThreadIds + threadId else current.pinnedThreadIds - threadId
        if (next == current.pinnedThreadIds) return
        prefs.edit().putStringSet(KEY_PINNED, next.map(Long::toString).toSet()).apply()
        state.value = current.copy(pinnedThreadIds = next)
    }

    override suspend fun setMuted(
        threadId: Long,
        muted: Boolean,
    ) {
        val current = state.value
        val next = if (muted) current.mutedThreadIds + threadId else current.mutedThreadIds - threadId
        if (next == current.mutedThreadIds) return
        prefs.edit().putStringSet(KEY_MUTED, next.map(Long::toString).toSet()).apply()
        state.value = current.copy(mutedThreadIds = next)
    }

    private fun read(): ConversationFlags =
        ConversationFlags(
            pinnedThreadIds = readIds(KEY_PINNED),
            mutedThreadIds = readIds(KEY_MUTED),
        )

    private fun readIds(key: String): Set<Long> =
        prefs
            .getStringSet(key, emptySet())
            .orEmpty()
            .mapNotNull(String::toLongOrNull)
            .toSet()

    private companion object {
        const val PREFS_NAME = "conversation_flags"
        const val KEY_PINNED = "pinned_thread_ids"
        const val KEY_MUTED = "muted_thread_ids"
    }
}
