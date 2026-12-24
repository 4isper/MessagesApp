package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.decryptBackup
import com.m4isper.messagesapp.domain.backup.isEncryptedBackup
import com.m4isper.messagesapp.domain.backup.parseBackupFile
import com.m4isper.messagesapp.domain.model.BackupImportResult
import com.m4isper.messagesapp.domain.repository.ConversationRepository

/**
 * Импортирует локальный файл переписки (свой JSON или XML SMS Backup & Restore)
 * в системный провайдер. Повторный импорт того же файла дублей не создаёт.
 * Зашифрованный файл открывается только с верным паролем.
 */
class ImportBackupUseCase(
    private val repository: ConversationRepository,
    private val applyPreferences: ApplyBackupPreferencesUseCase? = null,
) {
    suspend operator fun invoke(
        text: String,
        password: String? = null,
    ): BackupImportResult {
        val encrypted = isEncryptedBackup(text)
        val plain = if (encrypted) password?.let { secret -> decryptBackup(text, secret) } else text
        if (plain == null) {
            return if (encrypted && password == null) {
                BackupImportResult(passwordRequired = true)
            } else {
                BackupImportResult(wrongPassword = true)
            }
        }
        return importPlain(plain)
    }

    private suspend fun importPlain(text: String): BackupImportResult {
        val parsed = parseBackupFile(text) ?: return BackupImportResult()
        val written = repository.importMessages(parsed.messages)
        val prefs = parsed.preferences
        val apply = applyPreferences
        val restored =
            if (prefs != null && apply != null) {
                runCatching { apply(prefs) }.isSuccess
            } else {
                false
            }
        return BackupImportResult(
            format = parsed.format,
            imported = written.imported,
            duplicates = written.duplicates,
            skipped = parsed.skipped,
            failed = written.failed,
            preferencesRestored = restored,
        )
    }
}
