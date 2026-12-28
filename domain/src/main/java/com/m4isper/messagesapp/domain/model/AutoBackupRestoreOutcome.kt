package com.m4isper.messagesapp.domain.model

/** Итог восстановления из последней автокопии в выбранной папке. */
sealed interface AutoBackupRestoreOutcome {
    /** Папка не выбрана или в ней нет автокопий. */
    data object NoBackup : AutoBackupRestoreOutcome

    /** Свежая копия зашифрована: нужен пароль. */
    data class PasswordRequired(
        val fileName: String,
    ) : AutoBackupRestoreOutcome

    /** Пароль не подошёл или зашифрованная копия повреждена. */
    data class WrongPassword(
        val fileName: String,
    ) : AutoBackupRestoreOutcome

    /** Файл прочитан, но не распознан как бэкап приложения или SMS Backup & Restore. */
    data class Failed(
        val fileName: String,
    ) : AutoBackupRestoreOutcome

    /** Сообщения из копии импортированы (дубли пропущены импортом). */
    data class Restored(
        val fileName: String,
        val result: BackupImportResult,
    ) : AutoBackupRestoreOutcome
}
