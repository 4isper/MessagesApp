package com.m4isper.messagesapp.data.trash

import android.content.Context
import android.util.Log
import com.m4isper.messagesapp.domain.backup.parseBackupFile
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.Trash
import com.m4isper.messagesapp.domain.model.TrashEntry
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Корзина в приватной папке `files/trash`: каждый удалённый чат — отдельный JSON
 * с метаданными и стандартным backup-содержимым; восстановление идёт через тот же
 * импорт с дедупликацией, что и обычный импорт переписки.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class TrashRepositoryImpl(
    context: Context,
    private val conversations: ConversationRepository,
) : TrashRepository {
    private val directory = File(context.applicationContext.filesDir, TRASH_DIR)
    private val state = MutableStateFlow(readEntries())

    override fun observeEntries(): Flow<List<TrashEntry>> = state

    override suspend fun save(
        title: String,
        messages: List<BackupMessage>,
        deletedAtMillis: Long,
    ): String? =
        withContext(Dispatchers.IO) {
            val id = UUID.randomUUID().toString()
            val root =
                JSONObject().apply {
                    put(FIELD_ID, id)
                    put(FIELD_TITLE, title)
                    put(FIELD_DELETED_AT, deletedAtMillis)
                    put(FIELD_MESSAGE_COUNT, messages.size)
                    put(FIELD_PREVIEW, previewOf(messages))
                    put(FIELD_PAYLOAD, JSONObject(buildBackupJson(messages, deletedAtMillis)))
                }
            val saved =
                runCatching {
                    directory.mkdirs()
                    File(directory, "$id$SUFFIX").writeText(root.toString())
                    true
                }.onFailure { error -> Log.w(TAG, "Couldn't save chat to trash", error) }
                    .getOrDefault(false)
            if (saved) state.value = readEntries()
            id.takeIf { saved }
        }

    override suspend fun restore(id: String): Boolean =
        withContext(Dispatchers.IO) {
            val file = fileOf(id)
            val messages =
                file
                    ?.let(::parseRoot)
                    ?.optJSONObject(FIELD_PAYLOAD)
                    ?.toString()
                    ?.let(::parseBackupFile)
                    ?.messages
                    .orEmpty()
            if (messages.isEmpty()) return@withContext false
            val restored =
                runCatching { conversations.importMessages(messages) }
                    .onFailure { error -> Log.w(TAG, "Couldn't restore chat from trash", error) }
                    .getOrNull()
                    ?.let { result -> result.imported > 0 || result.duplicates > 0 }
                    ?: false
            if (restored) {
                file?.delete()
                state.value = readEntries()
            }
            restored
        }

    override suspend fun remove(id: String) =
        withContext(Dispatchers.IO) {
            fileOf(id)?.delete()
            state.value = readEntries()
        }

    override suspend fun prune(nowMillis: Long) =
        withContext(Dispatchers.IO) {
            val expired =
                directory
                    .listFiles { file -> file.isFile && file.name.endsWith(SUFFIX) }
                    .orEmpty()
                    .mapNotNull { file -> parseRoot(file)?.let { root -> file to root.optLong(FIELD_DELETED_AT, 0L) } }
                    .filter { (_, deletedAt) -> Trash.isExpired(deletedAt, nowMillis) }
            var changed = false
            expired.forEach { (file, _) -> if (file.delete()) changed = true }
            if (changed) state.value = readEntries()
        }

    private fun readEntries(): List<TrashEntry> =
        directory
            .listFiles { file -> file.isFile && file.name.endsWith(SUFFIX) }
            .orEmpty()
            .mapNotNull { file -> parseRoot(file)?.let { root -> entryOf(file, root) } }
            .sortedByDescending { entry -> entry.deletedAtMillis }

    private fun entryOf(
        file: File,
        root: JSONObject,
    ): TrashEntry? {
        val id = root.optString(FIELD_ID, file.nameWithoutExtension).takeIf { it.isNotBlank() } ?: return null
        return TrashEntry(
            id = id,
            title = root.optString(FIELD_TITLE, ""),
            deletedAtMillis = root.optLong(FIELD_DELETED_AT, 0L),
            messageCount = root.optInt(FIELD_MESSAGE_COUNT, 0),
            preview = root.optString(FIELD_PREVIEW, ""),
        )
    }

    private fun parseRoot(file: File): JSONObject? =
        runCatching { JSONObject(file.readText()) }
            .onFailure { error -> Log.w(TAG, "Skipping unreadable trash file ${file.name}", error) }
            .getOrNull()

    private fun fileOf(id: String): File? =
        if (isSafeId(id)) File(directory, "$id$SUFFIX").takeIf { it.isFile } else null

    private fun isSafeId(id: String): Boolean {
        if (id.isBlank()) return false
        val separators = id.any { ch -> ch == '/' || ch == '\\' }
        return !separators && ".." !in id
    }

    private fun previewOf(messages: List<BackupMessage>): String {
        val last = messages.lastOrNull() ?: return ""
        val text =
            last.body.ifBlank {
                last.attachments
                    .firstOrNull()
                    ?.fileName
                    .orEmpty()
            }
        return text
            .replace('\n', ' ')
            .replace('\r', ' ')
            .trim()
            .take(PREVIEW_LENGTH)
    }

    private companion object {
        const val TAG = "TrashRepository"
        const val TRASH_DIR = "trash"
        const val SUFFIX = ".json"
        const val FIELD_ID = "id"
        const val FIELD_TITLE = "title"
        const val FIELD_DELETED_AT = "deletedAtMillis"
        const val FIELD_MESSAGE_COUNT = "messageCount"
        const val FIELD_PREVIEW = "preview"
        const val FIELD_PAYLOAD = "payload"
        const val PREVIEW_LENGTH = 120
    }
}
