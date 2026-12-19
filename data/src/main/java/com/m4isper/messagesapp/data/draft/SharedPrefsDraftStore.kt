package com.m4isper.messagesapp.data.draft

import android.content.Context
import com.m4isper.messagesapp.domain.repository.DraftStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Черновики в приватных SharedPreferences. Запись идёт через `apply()` без
 * переключения потока: in-memory значение обновляется синхронно, поэтому
 * быстрые правки текста не обгоняют друг друга и не теряются при уходе с экрана.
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

    override suspend fun load(key: String): String = withContext(Dispatchers.IO) { prefs.getString(key, "").orEmpty() }

    override suspend fun save(
        key: String,
        text: String,
    ) {
        prefs.edit().putString(key, text).apply()
    }

    override suspend fun clear(key: String) {
        prefs.edit().remove(key).apply()
    }

    private companion object {
        const val PREFS_NAME = "drafts"
    }
}
