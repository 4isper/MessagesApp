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

    /** Включает или выключает отдельное окно тихих часов на выходных. */
    suspend fun setWeekendEnabled(enabled: Boolean) = store.setQuietHoursWeekendEnabled(enabled)

    /** Начало выходного окна тихих часов. */
    suspend fun setWeekendStart(minutes: Int) = store.setQuietHoursWeekendStart(QuietHours.normalizeMinutes(minutes))

    /** Окончание выходного окна тихих часов. */
    suspend fun setWeekendEnd(minutes: Int) = store.setQuietHoursWeekendEnd(QuietHours.normalizeMinutes(minutes))

    /** Пропускать ли тихие часы для закреплённых и избранных чатов. */
    suspend fun setSkipImportant(enabled: Boolean) = store.setQuietHoursSkipImportant(enabled)
}
