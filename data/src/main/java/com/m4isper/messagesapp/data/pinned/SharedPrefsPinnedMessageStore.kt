package com.m4isper.messagesapp.data.pinned

import android.content.Context
import com.m4isper.messagesapp.domain.repository.PinnedMessageStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Закреплённые сообщения в приватных SharedPreferences: упорядоченный список
 * ключей, новые сверху. Файл маленький, поэтому читается синхронно при создании,
 * а состояние обновляется сразу после записи.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsPinnedMessageStore(
    context: Context,
) : PinnedMessageStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observePinnedKeys(): Flow<List<String>> = state

    override suspend fun setPinned(
        key: String,
        pinned: Boolean,
    ) {
        val normalized = key.trim()
        if (normalized.isEmpty()) return
        val current = state.value
        val next =
            if (pinned) {
                (listOf(normalized) + current.filter { existing -> existing != normalized })
                    .take(PinnedMessageStore.MAX_COUNT)
            } else {
                current.filter { existing -> existing != normalized }
            }
        if (next == current) return
        prefs.edit().putString(KEY, next.joinToString(SEPARATOR)).apply()
        state.value = next
    }

    private fun read(): List<String> =
        prefs
            .getString(KEY, null)
            .orEmpty()
            .split(SEPARATOR)
            .map(String::trim)
            .filter { key -> key.isNotEmpty() }
            .distinct()

    private companion object {
        const val PREFS_NAME = "pinned_messages"
        const val KEY = "keys"
        const val SEPARATOR = "\n"
    }
}
