package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.autoBackupFileName
import com.m4isper.messagesapp.domain.backup.isAutoBackupDue
import com.m4isper.messagesapp.domain.model.AutoBackupOutcome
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
            else -> saveBackup(folder, now)
        }
    }

    private suspend fun saveBackup(
        folder: String,
        now: Long,
    ): AutoBackupOutcome {
        val fileName = autoBackupFileName(now)
        val content = buildBackupJson(repository.loadMessagesForBackup(), now)
        if (!storage.save(folder, fileName, content)) return AutoBackupOutcome.Failed
        settingsStore.setAutoBackupLastAtMillis(now)
        return AutoBackupOutcome.Saved(fileName)
    }
}
