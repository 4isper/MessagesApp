package com.m4isper.messagesapp.data.settings

import android.content.Context
import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.model.AutoReply
import com.m4isper.messagesapp.domain.repository.AutoReplyHistory
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** История автоответов в SharedPreferences: записи «время|адрес» живут только сутки. */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsAutoReplyHistory(
    context: Context,
) : AutoReplyHistory {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun lastReplyAt(address: String): Long =
        read().filter { (entryAddress, _) -> sameAddress(entryAddress, address) }.maxOfOrNull { it.second } ?: 0L

    override suspend fun countSince(sinceMillis: Long): Int =
        read().count { (_, timestamp) -> timestamp >= sinceMillis }

    override suspend fun record(
        address: String,
        atMillis: Long,
    ) {
        val now = System.currentTimeMillis()
        val next = read(now) + (address to atMillis)
        prefs
            .edit()
            .putStringSet(KEY_ENTRIES, next.map { (addr, timestamp) -> "$timestamp$SEPARATOR$addr" }.toSet())
            .apply()
    }

    private fun read(nowMillis: Long = System.currentTimeMillis()): List<Pair<String, Long>> =
        prefs
            .getStringSet(KEY_ENTRIES, emptySet())
            .orEmpty()
            .mapNotNull { entry ->
                val index = entry.indexOf(SEPARATOR)
                if (index <= 0) return@mapNotNull null
                val timestamp = entry.substring(0, index).toLongOrNull() ?: return@mapNotNull null
                val address = entry.substring(index + 1)
                if (address.isBlank()) return@mapNotNull null
                address to timestamp
            }.filter { (_, timestamp) -> nowMillis - timestamp <= AutoReply.MILLIS_PER_DAY }

    private companion object {
        const val PREFS_NAME = "auto_reply_history"
        const val KEY_ENTRIES = "entries"
        const val SEPARATOR = "|"
    }
}
