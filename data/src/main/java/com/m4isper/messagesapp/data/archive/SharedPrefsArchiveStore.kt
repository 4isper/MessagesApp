package com.m4isper.messagesapp.data.archive

import android.content.Context
import com.m4isper.messagesapp.domain.repository.ArchiveStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Архив диалогов в приватных SharedPreferences: множество id веток в виде строк.
 * Значение читается синхронно при создании (файл маленький), запись идёт через
 * `apply()`, а состояние обновляется сразу, чтобы UI не ждал диск.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsArchiveStore(
    context: Context,
) : ArchiveStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeArchivedThreadIds(): Flow<Set<Long>> = state

    override suspend fun setArchived(
        threadId: Long,
        archived: Boolean,
    ) {
        val current = state.value
        val next = if (archived) current + threadId else current - threadId
        if (next == current) return
        prefs.edit().putStringSet(KEY, next.map(Long::toString).toSet()).apply()
        state.value = next
    }

    private fun read(): Set<Long> =
        prefs
            .getStringSet(KEY, emptySet())
            .orEmpty()
            .mapNotNull(String::toLongOrNull)
            .toSet()

    private companion object {
        const val PREFS_NAME = "archive"
        const val KEY = "thread_ids"
    }
}
