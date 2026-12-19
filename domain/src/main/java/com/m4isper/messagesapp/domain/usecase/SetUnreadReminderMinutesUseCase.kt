package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.UnreadReminder
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Интервал напоминания о непрочитанном: 0 выключает повторные напоминания. */
class SetUnreadReminderMinutesUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(minutes: Int) {
        if (UnreadReminder.isValid(minutes)) store.setUnreadReminderMinutes(minutes)
    }
}
