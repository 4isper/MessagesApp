package com.m4isper.messagesapp.data.templates

import android.content.Context
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.repository.TemplatesStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Шаблоны быстрых ответов: JSON-массив объектов (id, text, category) в SharedPreferences. */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsTemplatesStore(
    context: Context,
) : TemplatesStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeTemplates(): Flow<List<MessageTemplate>> = state

    override suspend fun addTemplate(template: MessageTemplate) {
        val text = template.text.trim()
        val category = template.category.trim()
        if (text.isEmpty()) return
        if (state.value.any { it.text.equals(text, ignoreCase = true) && it.category == category }) return
        update(state.value + template.copy(text = text, category = category))
    }

    override suspend fun removeTemplate(id: String) {
        val next = state.value.filterNot { it.id == id }
        if (next.size != state.value.size) update(next)
    }

    private fun update(next: List<MessageTemplate>) {
        val array = JSONArray()
        next.forEach { template ->
            array.put(
                JSONObject().apply {
                    put(FIELD_ID, template.id)
                    put(FIELD_TEXT, template.text)
                    put(FIELD_CATEGORY, template.category)
                },
            )
        }
        prefs.edit().putString(KEY_TEMPLATES, array.toString()).apply()
        state.value = next
    }

    private fun read(): List<MessageTemplate> {
        val raw = prefs.getString(KEY_TEMPLATES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val seenIds = mutableSetOf<String>()
            val seenTexts = mutableSetOf<String>()
            (0 until array.length())
                .mapNotNull { index -> parseTemplate(array.opt(index), index) }
                .filter { template -> seenIds.add(template.id) && seenTexts.add(template.text.lowercase()) }
        }.getOrDefault(emptyList())
    }

    private fun parseTemplate(
        element: Any?,
        index: Int,
    ): MessageTemplate? =
        when (element) {
            is JSONObject -> {
                val text = element.optString(FIELD_TEXT).trim()
                if (text.isEmpty()) {
                    null
                } else {
                    MessageTemplate(
                        id = element.optString(FIELD_ID).ifBlank { legacyId(index) },
                        text = text,
                        category = element.optString(FIELD_CATEGORY).trim(),
                    )
                }
            }
            is String -> element.trim().takeIf { it.isNotEmpty() }?.let { MessageTemplate(legacyId(index), it) }
            else -> null
        }

    private fun legacyId(index: Int): String = "legacy-$index"

    private companion object {
        const val PREFS_NAME = "message_templates"
        const val KEY_TEMPLATES = "templates"
        const val FIELD_ID = "id"
        const val FIELD_TEXT = "text"
        const val FIELD_CATEGORY = "category"
    }
}
