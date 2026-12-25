package com.m4isper.messagesapp.data.trash

import android.content.Context
import android.util.Log
import com.m4isper.messagesapp.domain.backup.parseBackupFile
import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.Trash
import com.m4isper.messagesapp.domain.model.TrashEntry
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import com.m4isper.messagesapp.domain.util.ignoreFailure
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
@Suppress("TooManyFunctions") // Осознанно: операции корзины и служебный разбор её файлов в одном месте.
class TrashRepositoryImpl(
    context: Context,
    private val conversations: ConversationRepository,
    flagsStore: ConversationFlagsStore,
    private val customizationStore: ConversationCustomizationStore,
) : TrashRepository {
    private val directory = File(context.applicationContext.filesDir, TRASH_DIR)
    private val state = MutableStateFlow(readEntries())
    private val transfer = TrashRestoreTransfer(conversations, flagsStore, customizationStore)

    override fun observeEntries(): Flow<List<TrashEntry>> = state

    override suspend fun save(
        title: String,
        messages: List<BackupMessage>,
        deletedAtMillis: Long,
        sourceThreadId: Long?,
    ): String? =
        withContext(Dispatchers.IO) {
            val id = UUID.randomUUID().toString()
            val displayTitle =
                sourceThreadId
                    ?.let { threadId ->
                        runCatching { customizationStore.observeCustomizations().first()[threadId]?.title }
                            .getOrNull()
                            ?.takeIf { it.isNotBlank() }
                    } ?: title
            val root =
                JSONObject().apply {
                    put(FIELD_ID, id)
                    put(FIELD_TITLE, displayTitle)
                    put(FIELD_DELETED_AT, deletedAtMillis)
                    put(FIELD_MESSAGE_COUNT, messages.size)
                    put(FIELD_PREVIEW, previewOf(messages))
                    sourceThreadId?.let { put(FIELD_SOURCE_THREAD_ID, it) }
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
            val root = file?.let(::parseRoot)
            val messages =
                root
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
                val sourceThreadId =
                    root?.takeIf { it.has(FIELD_SOURCE_THREAD_ID) }?.optLong(FIELD_SOURCE_THREAD_ID)?.takeIf { it > 0 }
                transfer.apply(sourceThreadId, messages)
                state.value = readEntries()
            }
            restored
        }

    override suspend fun remove(id: String) =
        withContext(Dispatchers.IO) {
            fileOf(id)?.delete()
            state.value = readEntries()
        }

    override suspend fun removeAll() =
        withContext(Dispatchers.IO) {
            directory
                .listFiles { file -> file.isFile && file.name.endsWith(SUFFIX) }
                .orEmpty()
                .forEach { file -> file.delete() }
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
            sourceThreadId =
                if (root.has(FIELD_SOURCE_THREAD_ID)) {
                    root.optLong(FIELD_SOURCE_THREAD_ID).takeIf { it > 0 }
                } else {
                    null
                },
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
        const val FIELD_SOURCE_THREAD_ID = "sourceThreadId"
        const val PREVIEW_LENGTH = 120
    }
}

/**
 * При восстановлении чат получает новую ветку в провайдере; переносим на неё
 * локальное имя/заметку/цвет и флаги исходной ветки, чтобы чат выглядел как раньше.
 */
private class TrashRestoreTransfer(
    private val conversations: ConversationRepository,
    private val flagsStore: ConversationFlagsStore,
    private val customizationStore: ConversationCustomizationStore,
) {
    suspend fun apply(
        sourceThreadId: Long?,
        messages: List<BackupMessage>,
    ) {
        if (sourceThreadId == null || messages.isEmpty()) return
        val targetId = findRestoredThread(messages)
        if (targetId == null || targetId == sourceThreadId) return
        transferCustomization(sourceThreadId, targetId)
        transferFlags(sourceThreadId, targetId)
    }

    private suspend fun findRestoredThread(messages: List<BackupMessage>): Long? {
        val addresses = messages.map { it.address }.filter { it.isNotBlank() }.distinct()
        val list = runCatching { conversations.observeConversations().first() }.getOrNull() ?: return null
        return list
            .firstOrNull { conversation ->
                conversation.participants.any { participant ->
                    addresses.any { address -> sameAddress(address, participant.address) }
                }
            }?.threadId
    }

    private suspend fun transferCustomization(
        from: Long,
        to: Long,
    ) {
        val custom = runCatching { customizationStore.observeCustomizations().first()[from] }.getOrNull() ?: return
        ignoreFailure { customizationStore.setCustomization(to, custom) }
        ignoreFailure { customizationStore.setCustomization(from, ConversationCustomization()) }
    }

    private suspend fun transferFlags(
        from: Long,
        to: Long,
    ) {
        val flags = runCatching { flagsStore.observeFlags().first() }.getOrNull() ?: return
        val now = System.currentTimeMillis()
        if (flags.isPinned(from)) ignoreFailure { flagsStore.setPinned(to, true) }
        transferMute(from, to, flags, now)
        flags.soundUri(from)?.let { uri -> ignoreFailure { flagsStore.setSoundUri(to, uri) } }
        if (flags.isVibrationOff(from)) ignoreFailure { flagsStore.setVibration(to, false) }
        if (flags.isLocked(from)) ignoreFailure { flagsStore.setLocked(to, true) }
        val snoozedUntil = flags.snoozedUntilMillis[from] ?: 0L
        if (snoozedUntil > now) ignoreFailure { flagsStore.snoozeUntil(to, snoozedUntil) }
        if (flags.isAutoReplyOff(from)) ignoreFailure { flagsStore.setAutoReply(to, false) }
        if (flags.hidesPreview(from)) ignoreFailure { flagsStore.setHidePreview(to, true) }
        clearSourceFlags(from)
    }

    /** После переноса старые флаги исходной ветки больше не нужны: не копим orphan-данные. */
    private suspend fun clearSourceFlags(from: Long) {
        ignoreFailure { flagsStore.setPinned(from, false) }
        ignoreFailure { flagsStore.setMuted(from, false) }
        ignoreFailure { flagsStore.setSoundUri(from, null) }
        ignoreFailure { flagsStore.setVibration(from, true) }
        ignoreFailure { flagsStore.setLocked(from, false) }
        ignoreFailure { flagsStore.clearSnooze(from) }
        ignoreFailure { flagsStore.setAutoReply(from, true) }
        ignoreFailure { flagsStore.setHidePreview(from, false) }
    }

    private suspend fun transferMute(
        from: Long,
        to: Long,
        flags: com.m4isper.messagesapp.domain.model.ConversationFlags,
        now: Long,
    ) {
        if (!flags.isMuted(from, now)) return
        val permanent = from in flags.mutedThreadIds
        val until = flags.mutedUntilMillis[from] ?: 0L
        if (permanent) {
            ignoreFailure { flagsStore.setMuted(to, true) }
        } else if (until > now) {
            ignoreFailure { flagsStore.muteUntil(to, until) }
        }
    }
}
