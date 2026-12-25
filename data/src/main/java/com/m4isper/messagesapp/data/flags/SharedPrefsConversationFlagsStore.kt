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
@Suppress("TooManyFunctions") // Осознанно: один стор на все флаги диалогов.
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
        val nextUntil = current.mutedUntilMillis - threadId
        if (next == current.mutedThreadIds && nextUntil == current.mutedUntilMillis) return
        persistMutes(
            newMuted = next,
            oldMuted = current.mutedThreadIds,
            newUntil = nextUntil,
            oldUntil = current.mutedUntilMillis,
        )
        state.value = current.copy(mutedThreadIds = next, mutedUntilMillis = nextUntil)
    }

    override suspend fun muteUntil(
        threadId: Long,
        untilMillis: Long,
    ) {
        val current = state.value
        val nextMuted = current.mutedThreadIds - threadId
        val nextUntil = current.mutedUntilMillis + (threadId to untilMillis)
        if (nextMuted == current.mutedThreadIds && nextUntil == current.mutedUntilMillis) return
        persistMutes(
            newMuted = nextMuted,
            oldMuted = current.mutedThreadIds,
            newUntil = nextUntil,
            oldUntil = current.mutedUntilMillis,
        )
        state.value = current.copy(mutedThreadIds = nextMuted, mutedUntilMillis = nextUntil)
    }

    private fun persistMutes(
        newMuted: Set<Long>,
        oldMuted: Set<Long>,
        newUntil: Map<Long, Long>,
        oldUntil: Map<Long, Long>,
    ) {
        val editor = prefs.edit()
        if (newMuted != oldMuted) editor.putStringSet(KEY_MUTED, newMuted.map(Long::toString).toSet())
        if (newUntil != oldUntil) {
            editor.putStringSet(KEY_MUTED_UNTIL, encodeMillisMap(newUntil))
        }
        editor.apply()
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

    override suspend fun snoozeUntil(
        threadId: Long,
        untilMillis: Long,
    ) {
        val current = state.value
        val next = current.snoozedUntilMillis + (threadId to untilMillis)
        if (next == current.snoozedUntilMillis) return
        prefs.edit().putStringSet(KEY_SNOOZED_UNTIL, encodeMillisMap(next)).apply()
        state.value = current.copy(snoozedUntilMillis = next)
    }

    override suspend fun clearSnooze(threadId: Long) {
        val current = state.value
        val next = current.snoozedUntilMillis - threadId
        if (next == current.snoozedUntilMillis) return
        prefs.edit().putStringSet(KEY_SNOOZED_UNTIL, encodeMillisMap(next)).apply()
        state.value = current.copy(snoozedUntilMillis = next)
    }

    override suspend fun setAutoReply(
        threadId: Long,
        enabled: Boolean,
    ) {
        val current = state.value
        val next =
            if (enabled) {
                current.autoReplyOffThreadIds - threadId
            } else {
                current.autoReplyOffThreadIds + threadId
            }
        if (next == current.autoReplyOffThreadIds) return
        prefs.edit().putStringSet(KEY_AUTO_REPLY_OFF, next.map(Long::toString).toSet()).apply()
        state.value = current.copy(autoReplyOffThreadIds = next)
    }

    override suspend fun setHidePreview(
        threadId: Long,
        hidden: Boolean,
    ) {
        val current = state.value
        val next =
            if (hidden) {
                current.hidePreviewThreadIds + threadId
            } else {
                current.hidePreviewThreadIds - threadId
            }
        if (next == current.hidePreviewThreadIds) return
        prefs.edit().putStringSet(KEY_HIDE_PREVIEW, next.map(Long::toString).toSet()).apply()
        state.value = current.copy(hidePreviewThreadIds = next)
    }

    override suspend fun setAutoReplyText(
        threadId: Long,
        text: String?,
    ) {
        val current = state.value
        val normalized = text?.trim()?.takeIf { it.isNotEmpty() }
        val next =
            if (normalized == null) {
                current.autoReplyTexts - threadId
            } else {
                current.autoReplyTexts + (threadId to normalized)
            }
        if (next == current.autoReplyTexts) return
        prefs.edit().putStringSet(KEY_AUTO_REPLY_TEXTS, encodeTexts(next)).apply()
        state.value = current.copy(autoReplyTexts = next)
    }

    override suspend fun prune(existingThreadIds: Set<Long>) {
        val current = state.value
        val next =
            current.copy(
                pinnedThreadIds = current.pinnedThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                mutedThreadIds = current.mutedThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                mutedUntilMillis = current.mutedUntilMillis.filterKeys { it in existingThreadIds },
                soundUris = current.soundUris.filterKeys { it in existingThreadIds },
                vibrationOffThreadIds =
                    current.vibrationOffThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                lockedThreadIds = current.lockedThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                snoozedUntilMillis = current.snoozedUntilMillis.filterKeys { it in existingThreadIds },
                autoReplyOffThreadIds =
                    current.autoReplyOffThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                hidePreviewThreadIds =
                    current.hidePreviewThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                autoReplyTexts = current.autoReplyTexts.filterKeys { it in existingThreadIds },
            )
        if (next == current) return
        persistAll(next)
        state.value = next
    }

    private fun persistAll(flags: ConversationFlags) {
        prefs
            .edit()
            .putStringSet(KEY_PINNED, encodeIds(flags.pinnedThreadIds))
            .putStringSet(KEY_MUTED, encodeIds(flags.mutedThreadIds))
            .putStringSet(KEY_MUTED_UNTIL, encodeMillisMap(flags.mutedUntilMillis))
            .putStringSet(KEY_SOUNDS, encodeSounds(flags.soundUris))
            .putStringSet(KEY_VIBRATION_OFF, encodeIds(flags.vibrationOffThreadIds))
            .putStringSet(KEY_LOCKED, encodeIds(flags.lockedThreadIds))
            .putStringSet(KEY_SNOOZED_UNTIL, encodeMillisMap(flags.snoozedUntilMillis))
            .putStringSet(KEY_AUTO_REPLY_OFF, encodeIds(flags.autoReplyOffThreadIds))
            .putStringSet(KEY_HIDE_PREVIEW, encodeIds(flags.hidePreviewThreadIds))
            .putStringSet(KEY_AUTO_REPLY_TEXTS, encodeTexts(flags.autoReplyTexts))
            .apply()
    }

    private fun encodeIds(ids: Set<Long>): Set<String> = ids.map(Long::toString).toSet()

    private fun encodeSounds(uris: Map<Long, String>): Set<String> =
        uris.map { (id, value) -> "$id$ENTRY_SEPARATOR$value" }.toSet()

    /** Текст может содержать `|`, поэтому разделитель только между id и текстом. */
    private fun encodeTexts(texts: Map<Long, String>): Set<String> =
        texts.map { (id, value) -> "$id$ENTRY_SEPARATOR$value" }.toSet()

    private fun readTexts(): Map<Long, String> =
        prefs
            .getStringSet(KEY_AUTO_REPLY_TEXTS, emptySet())
            .orEmpty()
            .mapNotNull { entry ->
                val parts = entry.split(ENTRY_SEPARATOR, limit = 2)
                val id = parts.firstOrNull()?.toLongOrNull() ?: return@mapNotNull null
                val text = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                id to text
            }.toMap()

    private fun read(): ConversationFlags =
        ConversationFlags(
            pinnedThreadIds = readIds(KEY_PINNED),
            mutedThreadIds = readIds(KEY_MUTED),
            mutedUntilMillis = readMillisMap(KEY_MUTED_UNTIL),
            soundUris = readSounds(),
            vibrationOffThreadIds = readIds(KEY_VIBRATION_OFF),
            lockedThreadIds = readIds(KEY_LOCKED),
            snoozedUntilMillis = readMillisMap(KEY_SNOOZED_UNTIL),
            autoReplyOffThreadIds = readIds(KEY_AUTO_REPLY_OFF),
            hidePreviewThreadIds = readIds(KEY_HIDE_PREVIEW),
            autoReplyTexts = readTexts(),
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

    private fun readMillisMap(key: String): Map<Long, Long> =
        prefs
            .getStringSet(key, emptySet())
            .orEmpty()
            .mapNotNull { entry ->
                val parts = entry.split(ENTRY_SEPARATOR, limit = 2)
                val id = parts.firstOrNull()?.toLongOrNull() ?: return@mapNotNull null
                val until = parts.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
                id to until
            }.toMap()

    private fun encodeMillisMap(entries: Map<Long, Long>): Set<String> =
        entries.map { (id, until) -> "$id$ENTRY_SEPARATOR$until" }.toSet()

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
        const val KEY_MUTED_UNTIL = "muted_until"
        const val KEY_SOUNDS = "sound_uris"
        const val KEY_VIBRATION_OFF = "vibration_off_thread_ids"
        const val KEY_LOCKED = "locked_thread_ids"
        const val KEY_SNOOZED_UNTIL = "snoozed_until"
        const val KEY_AUTO_REPLY_OFF = "auto_reply_off_thread_ids"
        const val KEY_HIDE_PREVIEW = "hide_preview_thread_ids"
        const val KEY_AUTO_REPLY_TEXTS = "auto_reply_texts"
        const val ENTRY_SEPARATOR = "|"
    }
}
