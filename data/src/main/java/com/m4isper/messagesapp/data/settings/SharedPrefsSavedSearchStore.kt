package com.m4isper.messagesapp.data.settings

import android.content.Context
import com.m4isper.messagesapp.domain.repository.SavedSearchStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray

/** Сохранённые поисковые фильтры в SharedPreferences (JSON-массив, максимум 10). */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsSavedSearchStore(
    context: Context,
) : SavedSearchStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeSavedSearches(): Flow<List<String>> = state

    override suspend fun add(query: String) {
        val normalized = normalize(query)
        if (normalized.isEmpty() || normalized in state.value) return
        write((listOf(normalized) + state.value).take(MAX_SAVED))
    }

    override suspend fun remove(query: String) {
        val normalized = normalize(query)
        val next = state.value.filterNot { it.equals(normalized, ignoreCase = true) }
        if (next.size == state.value.size) return
        write(next)
    }

    private fun write(next: List<String>) {
        prefs.edit().putString(KEY_QUERIES, JSONArray(next).toString()).apply()
        state.value = next
    }

    private fun read(): List<String> {
        val raw = prefs.getString(KEY_QUERIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    normalize(array.optString(index)).takeIf { it.isNotEmpty() }?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun normalize(query: String): String = query.trim().replace(WHITESPACE, " ")

    private companion object {
        const val PREFS_NAME = "saved_searches"
        const val KEY_QUERIES = "queries"
        const val MAX_SAVED = 10
        val WHITESPACE = Regex("\\s+")
    }
}
