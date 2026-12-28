package com.m4isper.messagesapp.data.sms

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal const val SMS_MESSAGE_PREFIX = "sms-"
internal const val MMS_MESSAGE_PREFIX = "mms-"

/**
 * Локальная прочитанность поверх провайдера: приложение не SMS-приложение
 * по умолчанию и не может писать `read` в Telephony-провайдер. Ключи — как у
 * сообщений (`sms-<id>` / `mms-<id>`), значение — id диалога для счётчиков.
 */
data class LocalReadState(
    val readThreads: Map<String, Long> = emptyMap(),
    val unreadThreads: Map<String, Long> = emptyMap(),
) {
    fun effectiveRead(
        key: String,
        providerRead: Boolean,
    ): Boolean =
        when (key) {
            in unreadThreads -> false
            in readThreads -> true
            else -> providerRead
        }
}

/**
 * Отметки о прочтении в приватных SharedPreferences: чтение синхронное при
 * создании, запись через `apply()`, состояние обновляется сразу для UI.
 */
@Inject
@SingleIn(AppScope::class)
class LocalReadStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(read())

    val state: StateFlow<LocalReadState> = mutableState

    /** Ветка прочитана локально: непрочитанные в провайдере сообщения становятся прочитанными. */
    @Synchronized
    fun markThreadRead(
        threadId: Long,
        providerStates: Map<String, Boolean>,
    ) {
        val current = mutableState.value
        val read = current.readThreads.filterValues { id -> id != threadId }.toMutableMap()
        providerStates.forEach { (key, providerRead) ->
            if (!providerRead) read[key] = threadId
        }
        val unread = current.unreadThreads.filterValues { id -> id != threadId }
        publish(LocalReadState(readThreads = read, unreadThreads = unread))
    }

    /** Последнее сообщение ветки снова непрочитано; перекрывает прочитанность провайдера. */
    @Synchronized
    fun markMessageUnread(
        threadId: Long,
        key: String,
        providerRead: Boolean,
    ) {
        val current = mutableState.value
        val unread =
            if (providerRead) current.unreadThreads + (key to threadId) else current.unreadThreads - key
        publish(LocalReadState(readThreads = current.readThreads - key, unreadThreads = unread))
    }

    /** Провайдер принял запись: локальные перекрытия ветки больше не нужны. */
    @Synchronized
    fun clearThread(threadId: Long) {
        val current = mutableState.value
        publish(
            LocalReadState(
                readThreads = current.readThreads.filterValues { id -> id != threadId },
                unreadThreads = current.unreadThreads.filterValues { id -> id != threadId },
            ),
        )
    }

    private fun publish(next: LocalReadState) {
        if (next == mutableState.value) return
        prefs
            .edit()
            .putStringSet(KEY_READ, encode(next.readThreads))
            .putStringSet(KEY_UNREAD, encode(next.unreadThreads))
            .apply()
        mutableState.value = next
    }

    private fun read(): LocalReadState =
        LocalReadState(
            readThreads = parseEntries(prefs.getStringSet(KEY_READ, emptySet()).orEmpty()),
            unreadThreads = parseEntries(prefs.getStringSet(KEY_UNREAD, emptySet()).orEmpty()),
        )

    private fun encode(entries: Map<String, Long>): Set<String> =
        entries.map { (key, threadId) -> "$threadId:$key" }.toSet()

    private fun parseEntries(entries: Set<String>): Map<String, Long> =
        entries
            .mapNotNull { entry ->
                val separator = entry.indexOf(':')
                if (separator <= 0) return@mapNotNull null
                val threadId = entry.substring(0, separator).toLongOrNull() ?: return@mapNotNull null
                val key = entry.substring(separator + 1).takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                key to threadId
            }.toMap()

    private companion object {
        const val PREFS_NAME = "local_read"
        const val KEY_READ = "read_threads"
        const val KEY_UNREAD = "unread_threads"
    }
}
