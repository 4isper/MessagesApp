package com.m4isper.messagesapp.data.scheduled

import android.content.Context
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Отложенные SMS в приватных SharedPreferences (JSON-массив). */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsScheduledStore(
    context: Context,
) : ScheduledMessageStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeScheduledMessages(): Flow<List<ScheduledMessage>> = state

    override suspend fun add(message: ScheduledMessage) {
        update((state.value.filterNot { it.id == message.id } + message).sortedBy { it.sendAtMillis })
    }

    override suspend fun remove(id: String) {
        val next = state.value.filterNot { it.id == id }
        if (next.size != state.value.size) update(next)
    }

    private fun update(next: List<ScheduledMessage>) {
        val array =
            JSONArray().apply {
                next.forEach { message ->
                    put(
                        JSONObject().apply {
                            put("id", message.id)
                            put("address", message.address)
                            put("body", message.body)
                            put("sendAtMillis", message.sendAtMillis)
                            message.subscriptionId?.let { put("subscriptionId", it) }
                            message.threadId?.let { put("threadId", it) }
                        },
                    )
                }
            }
        prefs.edit().putString(KEY_MESSAGES, array.toString()).apply()
        state.value = next
    }

    private fun read(): List<ScheduledMessage> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    val address = item.optString("address")
                    val body = item.optString("body")
                    val sendAt = item.optLong("sendAtMillis")
                    if (isValid(id = id, address = address, body = body, sendAt = sendAt)) {
                        add(
                            ScheduledMessage(
                                id = id,
                                address = address,
                                body = body,
                                sendAtMillis = sendAt,
                                subscriptionId =
                                    if (item.has(
                                            "subscriptionId",
                                        )
                                    ) {
                                        item.optInt("subscriptionId")
                                    } else {
                                        null
                                    },
                                threadId = if (item.has("threadId")) item.optLong("threadId") else null,
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun isValid(
        id: String,
        address: String,
        body: String,
        sendAt: Long,
    ): Boolean {
        if (id.isEmpty() || address.isEmpty() || body.isEmpty()) return false
        return sendAt > 0
    }

    private companion object {
        const val PREFS_NAME = "scheduled_messages"
        const val KEY_MESSAGES = "messages"
    }
}
