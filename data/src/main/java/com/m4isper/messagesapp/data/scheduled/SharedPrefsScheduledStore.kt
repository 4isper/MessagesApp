package com.m4isper.messagesapp.data.scheduled

import android.content.Context
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledAttachment
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore
import com.m4isper.messagesapp.domain.util.ignoreFailure
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.DayOfWeek

/** Отложенные SMS в приватных SharedPreferences (JSON-массив). */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Suppress("TooManyFunctions") // Осознанно: JSON-сериализация и файлы вложений расписания в одном сторе.
class SharedPrefsScheduledStore(
    private val context: Context,
) : ScheduledMessageStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeScheduledMessages(): Flow<List<ScheduledMessage>> = state

    override suspend fun add(message: ScheduledMessage) {
        val previous = state.value.firstOrNull { it.id == message.id }
        val next = state.value.filterNot { it.id == message.id } + message
        update(next.sortedBy { it.sendAtMillis })
        previous?.let { old -> deleteStaleAttachments(old, message) }
    }

    override suspend fun remove(id: String) {
        val removed = state.value.firstOrNull { it.id == id }
        val next = state.value.filterNot { it.id == id }
        if (next.size != state.value.size) {
            update(next)
            removed?.attachments?.forEach { attachment -> deleteFile(attachment.filePath) }
        }
    }

    /** После правки удаляет файлы вложений, на которые новая версия записи уже не ссылается. */
    private fun deleteStaleAttachments(
        previous: ScheduledMessage,
        current: ScheduledMessage,
    ) {
        val kept = current.attachments.map { attachment -> attachment.filePath }.toSet()
        previous.attachments
            .filter { attachment -> attachment.filePath !in kept }
            .forEach { attachment -> deleteFile(attachment.filePath) }
    }

    private fun deleteFile(path: String) {
        ignoreFailure {
            val file = File(path)
            val root = File(context.applicationContext.filesDir, ATTACHMENTS_DIR).canonicalPath
            if (file.canonicalPath.startsWith(root)) {
                file.delete()
                file.parentFile?.takeIf { parent -> parent.listFiles().isNullOrEmpty() }?.delete()
            }
        }
    }

    private fun update(next: List<ScheduledMessage>) {
        val array = JSONArray().apply { next.forEach { message -> put(messageJson(message)) } }
        prefs.edit().putString(KEY_MESSAGES, array.toString()).apply()
        state.value = next
    }

    private fun messageJson(message: ScheduledMessage): JSONObject =
        JSONObject().apply {
            put("id", message.id)
            put("address", message.address)
            put("body", message.body)
            put("sendAtMillis", message.sendAtMillis)
            message.subscriptionId?.let { put("subscriptionId", it) }
            message.threadId?.let { put("threadId", it) }
            if (message.repeat != RepeatRule.NONE) put("repeat", message.repeat.name)
            if (message.repeatDays.isNotEmpty()) {
                put("repeatDays", JSONArray(message.repeatDays.map { day -> day.name }))
            }
            if (message.subject.isNotBlank()) put("subject", message.subject)
            if (message.attachments.isNotEmpty()) put("attachments", attachmentsJson(message.attachments))
        }

    private fun attachmentsJson(attachments: List<ScheduledAttachment>): JSONArray =
        JSONArray().apply {
            attachments.forEach { attachment ->
                put(
                    JSONObject().apply {
                        put("contentType", attachment.contentType)
                        put("fileName", attachment.fileName)
                        put("filePath", attachment.filePath)
                        put("sizeBytes", attachment.sizeBytes)
                    },
                )
            }
        }

    private fun read(): List<ScheduledMessage> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.let(::messageOf)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun messageOf(item: JSONObject): ScheduledMessage? {
        val id = item.optString("id")
        val address = item.optString("address")
        val body = item.optString("body")
        val sendAt = item.optLong("sendAtMillis")
        val subject = item.optString("subject").trim()
        val attachments = attachmentsOf(item.optJSONArray("attachments"))
        if (!isValid(
                id = id,
                address = address,
                body = body,
                sendAt = sendAt,
                hasMms =
                    subject.isNotEmpty() || attachments.isNotEmpty(),
            )
        ) {
            return null
        }
        return ScheduledMessage(
            id = id,
            address = address,
            body = body,
            sendAtMillis = sendAt,
            subscriptionId = if (item.has("subscriptionId")) item.optInt("subscriptionId") else null,
            threadId = if (item.has("threadId")) item.optLong("threadId") else null,
            repeat = if (item.has("repeat")) RepeatRule.fromName(item.optString("repeat")) else RepeatRule.NONE,
            repeatDays = repeatDaysOf(item.optJSONArray("repeatDays")),
            subject = subject,
            attachments = attachments,
        )
    }

    private fun repeatDaysOf(array: JSONArray?): Set<DayOfWeek> {
        if (array == null) return emptySet()
        val byName = DayOfWeek.entries.associateBy { day -> day.name }
        return buildSet {
            for (index in 0 until array.length()) {
                byName[array.optString(index)]?.let(::add)
            }
        }
    }

    private fun attachmentsOf(array: JSONArray?): List<ScheduledAttachment> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val contentType = item.optString("contentType").trim()
                val filePath = item.optString("filePath").trim()
                if (contentType.isNotEmpty() && filePath.isNotEmpty()) {
                    add(
                        ScheduledAttachment(
                            contentType = contentType,
                            fileName = item.optString("fileName"),
                            filePath = filePath,
                            sizeBytes = item.optLong("sizeBytes", 0L),
                        ),
                    )
                }
            }
        }
    }

    private fun isValid(
        id: String,
        address: String,
        body: String,
        sendAt: Long,
        hasMms: Boolean,
    ): Boolean {
        val hasTarget = id.isNotEmpty() && address.isNotEmpty()
        val hasContent = body.isNotEmpty() || hasMms
        return hasTarget && hasContent && sendAt > 0
    }

    private companion object {
        const val PREFS_NAME = "scheduled_messages"
        const val KEY_MESSAGES = "messages"
        const val ATTACHMENTS_DIR = "scheduled_mms"
    }
}
