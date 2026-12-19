package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

class SetNotificationsEnabledUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(enabled: Boolean) {
        store.setNotificationsEnabled(enabled)
    }
}
