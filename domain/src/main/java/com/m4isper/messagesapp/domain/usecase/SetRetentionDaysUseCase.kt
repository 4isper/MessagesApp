package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.Retention
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Срок хранения сообщений в днях: допустимые значения из [Retention.DAY_OPTIONS]. */
class SetRetentionDaysUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(days: Int) {
        if (Retention.isValidDays(days)) store.setRetentionDays(days)
    }
}
