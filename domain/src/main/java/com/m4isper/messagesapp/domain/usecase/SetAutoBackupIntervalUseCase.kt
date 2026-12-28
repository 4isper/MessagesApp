package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.AutoBackup
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Интервал автобэкапа в днях: допустимые значения из [AutoBackup.INTERVAL_OPTIONS]. */
class SetAutoBackupIntervalUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(days: Int) {
        store.setAutoBackupIntervalDays(AutoBackup.normalizeInterval(days))
    }
}
