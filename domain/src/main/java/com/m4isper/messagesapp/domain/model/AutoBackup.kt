package com.m4isper.messagesapp.domain.model

/** Настройки автоматической резервной копии в выбранную через SAF папку. */
object AutoBackup {
    const val OFF = 0
    const val DAILY = 1
    const val WEEKLY = 7
    const val MONTHLY = 30

    /** Допустимые интервалы автобэкапа в днях; 0 — выключен. */
    val INTERVAL_OPTIONS: List<Int> = listOf(OFF, DAILY, WEEKLY, MONTHLY)

    /** Сколько последних копий оставлять в папке: более старые удаляются при записи. */
    const val KEEP_FILES = 5

    /** Сколько последних попыток хранить в локальной истории автобэкапов. */
    const val HISTORY_LIMIT = 5

    const val FILE_PREFIX = "messages-auto-backup-"
    const val FILE_SUFFIX = ".json"

    fun normalizeInterval(days: Int): Int = days.takeIf { it in INTERVAL_OPTIONS } ?: OFF
}

/** Запись локальной истории автобэкапов: файл, время, размер и удалась ли запись. */
data class AutoBackupRecord(
    val fileName: String,
    val atMillis: Long,
    val bytes: Long = 0L,
    val success: Boolean = true,
)

/** Прочитанная автокопия из папки: имя файла и его содержимое (обычный или зашифрованный JSON). */
data class AutoBackupSnapshot(
    val fileName: String,
    val content: String,
)

/** Итог запуска автобэкапа: сохранили, ещё не время, выключен или не удалось записать. */
sealed interface AutoBackupOutcome {
    data object Disabled : AutoBackupOutcome

    data object NotDue : AutoBackupOutcome

    data object Failed : AutoBackupOutcome

    data class Saved(
        val fileName: String,
    ) : AutoBackupOutcome
}
