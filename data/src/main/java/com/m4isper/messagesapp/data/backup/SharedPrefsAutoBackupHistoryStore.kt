package com.m4isper.messagesapp.data.backup

import android.content.Context
import com.m4isper.messagesapp.domain.model.AutoBackup
import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import com.m4isper.messagesapp.domain.repository.AutoBackupHistoryStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** История последних автобэкапов в приватных SharedPreferences (до [AutoBackup.HISTORY_LIMIT] записей). */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsAutoBackupHistoryStore(
    context: Context,
) : AutoBackupHistoryStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeHistory(): Flow<List<AutoBackupRecord>> = state

    override suspend fun record(record: AutoBackupRecord) {
        if (record.fileName.isBlank() || record.atMillis <= 0L) return
        val next =
            (state.value + record)
                .sortedByDescending { item -> item.atMillis }
                .take(AutoBackup.HISTORY_LIMIT)
        prefs.edit().putStringSet(KEY_RECORDS, next.map(::encode).toSet()).apply()
        state.value = next
    }

    private fun encode(record: AutoBackupRecord): String =
        "${record.atMillis}$SEPARATOR${record.bytes}$SEPARATOR${if (record.success) 1 else 0}$SEPARATOR${record.fileName}"

    private fun read(): List<AutoBackupRecord> =
        prefs
            .getStringSet(KEY_RECORDS, emptySet())
            .orEmpty()
            .mapNotNull(::decode)
            .sortedByDescending { item -> item.atMillis }
            .take(AutoBackup.HISTORY_LIMIT)

    private fun decode(entry: String): AutoBackupRecord? {
        val parts = entry.split(SEPARATOR, limit = ENTRY_PARTS)
        if (parts.size < ENTRY_PARTS) return null
        val atMillis = parts[INDEX_AT].toLongOrNull()?.takeIf { it > 0L }
        val bytes = parts[INDEX_BYTES].toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val fileName = parts[INDEX_NAME].trim()
        return if (atMillis == null || fileName.isEmpty()) {
            null
        } else {
            AutoBackupRecord(
                fileName = fileName,
                atMillis = atMillis,
                bytes = bytes,
                success = parts[INDEX_SUCCESS] == SUCCESS_VALUE,
            )
        }
    }

    private companion object {
        const val PREFS_NAME = "auto_backup_history"
        const val KEY_RECORDS = "records"
        const val SEPARATOR = "|"
        const val ENTRY_PARTS = 4
        const val INDEX_AT = 0
        const val INDEX_BYTES = 1
        const val INDEX_SUCCESS = 2
        const val INDEX_NAME = 3
        const val SUCCESS_VALUE = "1"
    }
}
