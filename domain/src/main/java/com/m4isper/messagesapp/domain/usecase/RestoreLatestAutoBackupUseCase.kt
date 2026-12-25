package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.AutoBackupRestoreOutcome
import com.m4isper.messagesapp.domain.model.BackupImportResult
import com.m4isper.messagesapp.domain.repository.AutoBackupStorage
import com.m4isper.messagesapp.domain.repository.SettingsStore
import kotlinx.coroutines.flow.first

/**
 * Восстанавливает переписку из самой свежей автокопии в выбранной папке:
 * читает файл, расшифровывает паролем (если нужно) и импортирует с дедупликацией.
 */
class RestoreLatestAutoBackupUseCase(
    private val settingsStore: SettingsStore,
    private val storage: AutoBackupStorage,
    private val importBackup: ImportBackupUseCase,
) {
    suspend operator fun invoke(
        password: String? = null,
        fileName: String? = null,
    ): AutoBackupRestoreOutcome {
        val snapshot =
            settingsStore
                .observeSettings()
                .first()
                .autoBackupFolderUri
                .takeIf { folder -> folder.isNotBlank() }
                ?.let { folder ->
                    val chosen = fileName?.trim().orEmpty()
                    if (chosen.isNotEmpty()) storage.read(folder, chosen) else storage.readLatest(folder)
                }
        return if (snapshot == null) {
            AutoBackupRestoreOutcome.NoBackup
        } else {
            outcomeOf(snapshot.fileName, importBackup(snapshot.content, password))
        }
    }

    private fun outcomeOf(
        fileName: String,
        result: BackupImportResult,
    ): AutoBackupRestoreOutcome =
        when {
            result.passwordRequired -> AutoBackupRestoreOutcome.PasswordRequired(fileName)
            result.wrongPassword -> AutoBackupRestoreOutcome.WrongPassword(fileName)
            result.format == null -> AutoBackupRestoreOutcome.Failed(fileName)
            else -> AutoBackupRestoreOutcome.Restored(fileName, result)
        }
}
