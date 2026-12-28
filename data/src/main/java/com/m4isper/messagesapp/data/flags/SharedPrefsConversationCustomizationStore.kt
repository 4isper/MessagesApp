package com.m4isper.messagesapp.data.flags

import android.content.Context
import android.util.Log
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONException
import org.json.JSONObject

/** Локальные имена, заметки и цвета чатов в SharedPreferences одним JSON-объектом. */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsConversationCustomizationStore(
    context: Context,
) : ConversationCustomizationStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeCustomizations(): Flow<Map<Long, ConversationCustomization>> = state

    override suspend fun setCustomization(
        threadId: Long,
        customization: ConversationCustomization,
    ) {
        val current = state.value
        val next =
            if (customization.isEmpty) {
                current - threadId
            } else {
                current + (threadId to customization)
            }
        if (next == current) return
        persist(next)
        state.value = next
    }

    override suspend fun prune(existingThreadIds: Set<Long>) {
        val current = state.value
        val next = current.filterKeys { it in existingThreadIds }
        if (next == current) return
        persist(next)
        state.value = next
    }

    private fun persist(next: Map<Long, ConversationCustomization>) {
        val root = JSONObject()
        next.forEach { (id, item) ->
            root.put(
                id.toString(),
                JSONObject().apply {
                    put(FIELD_TITLE, item.title)
                    put(FIELD_NOTE, item.note)
                    item.colorIndex?.let { color -> put(FIELD_COLOR, color) }
                },
            )
        }
        prefs.edit().putString(KEY_ITEMS, root.toString()).apply()
    }

    private fun read(): Map<Long, ConversationCustomization> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            root
                .keys()
                .asSequence()
                .mapNotNull { key ->
                    key.toLongOrNull()?.let { id ->
                        root.optJSONObject(key)?.let { item -> id to item.toCustomization() }
                    }
                }.toMap()
        } catch (e: JSONException) {
            Log.w(TAG, "Corrupt chat customization store, ignoring", e)
            emptyMap()
        }
    }

    private fun JSONObject.toCustomization(): ConversationCustomization {
        val color = if (has(FIELD_COLOR)) optInt(FIELD_COLOR, -1).takeIf { it >= 0 } else null
        return ConversationCustomization(
            title = optString(FIELD_TITLE, ""),
            note = optString(FIELD_NOTE, ""),
            colorIndex = color,
        )
    }

    private companion object {
        const val PREFS_NAME = "conversation_customization"
        const val KEY_ITEMS = "items_json"
        const val FIELD_TITLE = "title"
        const val FIELD_NOTE = "note"
        const val FIELD_COLOR = "color"
        const val TAG = "ChatCustomization"
    }
}
