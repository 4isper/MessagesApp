package com.m4isper.messagesapp.domain.model

import com.m4isper.messagesapp.domain.backup.isAutoBackupDue

/** Состояние автоматического резервного копирования для карточки «Здоровье автобэкапа». */
enum class AutoBackupState {
    OFF,
    NEVER,
    FAILED,
    OVERDUE,
    OK,
}

/** Сводка здоровья автобэкапа: состояние, времена последних копии и сбоя, размер последней копии. */
data class AutoBackupStatus(
    val state: AutoBackupState = AutoBackupState.OFF,
    val lastSuccessAtMillis: Long = 0L,
    val lastFailedAtMillis: Long = 0L,
    val lastBytes: Long = 0L,
    val intervalDays: Int = 0,
)

/**
 * Здоровье автобэкапа по настройкам и часам: выключен, ещё не было копий,
 * последняя попытка не удалась, копия просрочена или всё в порядке.
 */
fun autoBackupStatus(
    settings: AppSettings,
    nowMillis: Long = System.currentTimeMillis(),
): AutoBackupStatus {
    val configured = settings.autoBackupIntervalDays > 0 && settings.autoBackupFolderUri.isNotBlank()
    val state =
        when {
            !configured -> AutoBackupState.OFF
            settings.autoBackupLastFailedAtMillis > settings.autoBackupLastAtMillis -> AutoBackupState.FAILED
            settings.autoBackupLastAtMillis <= 0L -> AutoBackupState.NEVER
            isAutoBackupDue(settings.autoBackupLastAtMillis, settings.autoBackupIntervalDays, nowMillis) ->
                AutoBackupState.OVERDUE
            else -> AutoBackupState.OK
        }
    return AutoBackupStatus(
        state = state,
        lastSuccessAtMillis = settings.autoBackupLastAtMillis,
        lastFailedAtMillis = settings.autoBackupLastFailedAtMillis,
        lastBytes = settings.autoBackupLastBytes,
        intervalDays = settings.autoBackupIntervalDays,
    )
}
