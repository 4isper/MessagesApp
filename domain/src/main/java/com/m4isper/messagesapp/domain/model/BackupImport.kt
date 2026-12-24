package com.m4isper.messagesapp.domain.model

import com.m4isper.messagesapp.domain.backup.BackupPreferences

/** Формат файла, из которого импортируется переписка. */
enum class BackupFormat { JSON, SMS_BACKUP_XML }

/** Итог импорта для экрана настроек: что распознали, сколько добавили и пропустили. */
data class BackupImportResult(
    /** `null`, если файл не похож ни на один поддерживаемый формат. */
    val format: BackupFormat? = null,
    val imported: Int = 0,
    /** Записи, которые уже были в провайдере (повторный импорт того же файла). */
    val duplicates: Int = 0,
    /** Повреждённые записи и MMS из XML SMS Backup & Restore: они не переносятся. */
    val skipped: Int = 0,
    /** Записи, которые провайдер не дал записать. */
    val failed: Int = 0,
    /** Файл зашифрован паролем, но пароль ещё не передан. */
    val passwordRequired: Boolean = false,
    /** Пароль не подошёл или зашифрованный файл повреждён. */
    val wrongPassword: Boolean = false,
    /** Вместе с сообщениями восстановлены настройки, шаблоны и правила. */
    val preferencesRestored: Boolean = false,
) {
    val recognized: Boolean
        get() = format != null
}

/** Разобранный файл импорта: готовые SMS и MMS и счётчик пропущенных (битые записи). */
data class ParsedBackup(
    val format: BackupFormat,
    val messages: List<BackupMessage>,
    val skipped: Int,
    /** Настройки и правила из собственного JSON-бэкапа; в XML их нет. */
    val preferences: BackupPreferences? = null,
)

/** Итог записи пачки сообщений в провайдер (без учёта разбора файла). */
data class ImportWriteResult(
    val imported: Int,
    val duplicates: Int,
    val failed: Int,
)
