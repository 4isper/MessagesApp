package com.m4isper.messagesapp.data.starred

import android.content.Context
import com.m4isper.messagesapp.domain.repository.StarredStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Избранные сообщения в приватных SharedPreferences: множество ключей `sms-<id>` / `mms-<id>`.
 * Значение читается синхронно при создании (файл маленький), запись идёт через `apply()`,
 * а состояние обновляется сразу, чтобы UI не ждал диск.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsStarredStore(
    context: Context,
) : StarredStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeStarredKeys(): Flow<Set<String>> = state

    override suspend fun setStarred(
        key: String,
        starred: Boolean,
    ) {
        val normalized = key.trim()
        if (normalized.isEmpty()) return
        val current = state.value
        val next = if (starred) current + normalized else current - normalized
        if (next == current) return
        prefs.edit().putStringSet(KEY, next).apply()
        state.value = next
    }

    private fun read(): Set<String> =
        prefs
            .getStringSet(KEY, emptySet())
            .orEmpty()
            .map(String::trim)
            .filter { it.isNotEmpty() }
            .toSet()

    private companion object {
        const val PREFS_NAME = "starred_messages"
        const val KEY = "keys"
    }
}
