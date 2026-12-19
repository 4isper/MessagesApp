package com.m4isper.messagesapp.data.templates

import android.content.Context
import com.m4isper.messagesapp.domain.repository.TemplatesStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray

/** Шаблоны быстрых ответов: упорядоченный JSON-массив строк в SharedPreferences. */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsTemplatesStore(
    context: Context,
) : TemplatesStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeTemplates(): Flow<List<String>> = state

    override suspend fun addTemplate(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed in state.value) return
        update(state.value + trimmed)
    }

    override suspend fun removeTemplate(text: String) {
        val next = state.value - text
        if (next.size != state.value.size) update(next)
    }

    private fun update(next: List<String>) {
        prefs.edit().putString(KEY_TEMPLATES, JSONArray(next).toString()).apply()
        state.value = next
    }

    private fun read(): List<String> {
        val raw = prefs.getString(KEY_TEMPLATES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val value = array.optString(index).trim()
                    if (value.isNotEmpty() && value !in this) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val PREFS_NAME = "message_templates"
        const val KEY_TEMPLATES = "templates"
    }
}
