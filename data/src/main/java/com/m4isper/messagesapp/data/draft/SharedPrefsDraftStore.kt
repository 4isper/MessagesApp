package com.m4isper.messagesapp.data.draft

import android.content.Context
import com.m4isper.messagesapp.domain.conversations.threadIdOfKey
import com.m4isper.messagesapp.domain.repository.DraftStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * Черновики в приватных SharedPreferences. Запись идёт через `apply()` без
 * переключения потока: in-memory значение обновляется синхронно, поэтому
 * быстрые правки текста не обгоняют друг друга и не теряются при уходе с экрана.
 * Состояние наблюдается списком диалогов для пометки «Черновик: …».
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsDraftStore(
    private val context: Context,
) : DraftStore {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val state by lazy { MutableStateFlow(readAll()) }

    override suspend fun load(key: String): String = withContext(Dispatchers.IO) { prefs.getString(key, "").orEmpty() }

    override suspend fun save(
        key: String,
        text: String,
    ) {
        prefs.edit().putString(key, text).apply()
        state.value = state.value + (key to text)
    }

    override suspend fun clear(key: String) {
        prefs.edit().remove(key).apply()
        state.value = state.value - key
    }

    override fun observeDrafts(): Flow<Map<String, String>> = state

    override suspend fun prune(existingThreadIds: Set<Long>) {
        withContext(Dispatchers.IO) {
            val stale =
                prefs.all.keys.filter { key ->
                    val threadId = threadIdOfKey(key)
                    threadId != null && threadId !in existingThreadIds
                }
            if (stale.isEmpty()) return@withContext
            val editor = prefs.edit()
            stale.forEach(editor::remove)
            editor.apply()
            state.value = state.value - stale.toSet()
        }
    }

    private fun readAll(): Map<String, String> =
        prefs
            .all
            .mapNotNull { (key, value) -> (value as? String)?.let { key to it } }
            .filter { (_, value) -> value.isNotBlank() }
            .toMap()

    private companion object {
        const val PREFS_NAME = "drafts"
    }
}
