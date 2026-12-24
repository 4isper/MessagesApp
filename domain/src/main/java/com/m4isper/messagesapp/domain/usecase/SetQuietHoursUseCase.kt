package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.QuietHours
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Настройки тихих часов: включение и границы окна в минутах от полуночи. */
class SetQuietHoursUseCase(
    private val store: SettingsStore,
) {
    suspend fun setEnabled(enabled: Boolean) = store.setQuietHoursEnabled(enabled)

    suspend fun setStart(minutes: Int) = store.setQuietHoursStart(QuietHours.normalizeMinutes(minutes))

    suspend fun setEnd(minutes: Int) = store.setQuietHoursEnd(QuietHours.normalizeMinutes(minutes))
}
