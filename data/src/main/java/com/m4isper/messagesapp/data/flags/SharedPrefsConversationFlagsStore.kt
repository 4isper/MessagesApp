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

/** Закреплённые, беззвучные, настроенные по звуку/вибрации и закрытые замком диалоги в SharedPreferences. */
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

    override suspend fun setSoundUri(
        threadId: Long,
        uri: String?,
    ) {
        val current = state.value
        val next =
            if (uri.isNullOrBlank()) {
                current.soundUris - threadId
            } else {
                current.soundUris + (threadId to uri)
            }
        if (next == current.soundUris) return
        val stored = next.map { (id, value) -> "$id$ENTRY_SEPARATOR$value" }.toSet()
        prefs.edit().putStringSet(KEY_SOUNDS, stored).apply()
        state.value = current.copy(soundUris = next)
    }

    override suspend fun setVibration(
        threadId: Long,
        enabled: Boolean,
    ) {
        val current = state.value
        val next =
            if (enabled) {
                current.vibrationOffThreadIds - threadId
            } else {
                current.vibrationOffThreadIds + threadId
            }
        if (next == current.vibrationOffThreadIds) return
        prefs.edit().putStringSet(KEY_VIBRATION_OFF, next.map(Long::toString).toSet()).apply()
        state.value = current.copy(vibrationOffThreadIds = next)
    }

    override suspend fun setLocked(
        threadId: Long,
        locked: Boolean,
    ) {
        val current = state.value
        val next = if (locked) current.lockedThreadIds + threadId else current.lockedThreadIds - threadId
        if (next == current.lockedThreadIds) return
        prefs.edit().putStringSet(KEY_LOCKED, next.map(Long::toString).toSet()).apply()
        state.value = current.copy(lockedThreadIds = next)
    }

    override suspend fun clearLocked() {
        val current = state.value
        if (current.lockedThreadIds.isEmpty()) return
        prefs.edit().remove(KEY_LOCKED).apply()
        state.value = current.copy(lockedThreadIds = emptySet())
    }

    private fun read(): ConversationFlags =
        ConversationFlags(
            pinnedThreadIds = readIds(KEY_PINNED),
            mutedThreadIds = readIds(KEY_MUTED),
            soundUris = readSounds(),
            vibrationOffThreadIds = readIds(KEY_VIBRATION_OFF),
            lockedThreadIds = readIds(KEY_LOCKED),
        )

    private fun readSounds(): Map<Long, String> =
        prefs
            .getStringSet(KEY_SOUNDS, emptySet())
            .orEmpty()
            .mapNotNull { entry ->
                val parts = entry.split(ENTRY_SEPARATOR, limit = 2)
                val id = parts.firstOrNull()?.toLongOrNull() ?: return@mapNotNull null
                val uri = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                id to uri
            }.toMap()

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
        const val KEY_SOUNDS = "sound_uris"
        const val KEY_VIBRATION_OFF = "vibration_off_thread_ids"
        const val KEY_LOCKED = "locked_thread_ids"
        const val ENTRY_SEPARATOR = "|"
    }
}
