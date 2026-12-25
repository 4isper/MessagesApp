package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.autoBackupFileName
import com.m4isper.messagesapp.domain.backup.encryptBackup
import com.m4isper.messagesapp.domain.backup.isAutoBackupDue
import com.m4isper.messagesapp.domain.model.AutoBackupOutcome
import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import com.m4isper.messagesapp.domain.repository.AutoBackupHistoryStore
import com.m4isper.messagesapp.domain.repository.AutoBackupStorage
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.SettingsStore
import kotlinx.coroutines.flow.first

/**
 * Автоматическая резервная копия: если папка выбрана, интервал включён и срок подошёл
 * (или [force]), пишет JSON в папку SAF и запоминает время последней удачной копии.
 */
class RunAutoBackupUseCase(
    private val settingsStore: SettingsStore,
    private val repository: ConversationRepository,
    private val storage: AutoBackupStorage,
    private val preferences: CollectBackupPreferencesUseCase? = null,
    private val history: AutoBackupHistoryStore? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(force: Boolean = false): AutoBackupOutcome {
        val settings = settingsStore.observeSettings().first()
        val folder = settings.autoBackupFolderUri
        val now = clock()
        return when {
            folder.isBlank() -> AutoBackupOutcome.Disabled
            !force && settings.autoBackupIntervalDays <= 0 -> AutoBackupOutcome.Disabled
            !force && !isAutoBackupDue(settings.autoBackupLastAtMillis, settings.autoBackupIntervalDays, now) ->
                AutoBackupOutcome.NotDue
            else -> saveBackup(folder, now, settings.autoBackupPassword)
        }
    }

    private suspend fun saveBackup(
        folder: String,
        now: Long,
        password: String,
    ): AutoBackupOutcome {
        val fileName = autoBackupFileName(now)
        val json = buildBackupJson(repository.loadMessagesForBackup(), now, preferences?.invoke())
        val content = if (password.isEmpty()) json else encryptBackup(json, password)
        if (!storage.save(folder, fileName, content)) {
            settingsStore.setAutoBackupLastFailedAtMillis(now)
            history?.record(AutoBackupRecord(fileName, now, bytes = 0L, success = false))
            return AutoBackupOutcome.Failed
        }
        val bytes = content.toByteArray(Charsets.UTF_8).size.toLong()
        settingsStore.setAutoBackupLastAtMillis(now)
        settingsStore.setAutoBackupLastBytes(bytes)
        settingsStore.setAutoBackupLastFailedAtMillis(0L)
        history?.record(AutoBackupRecord(fileName, now, bytes, success = true))
        return AutoBackupOutcome.Saved(fileName)
    }
}
