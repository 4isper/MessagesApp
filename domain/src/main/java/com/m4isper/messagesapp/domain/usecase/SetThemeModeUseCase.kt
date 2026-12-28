package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.repository.SettingsStore

class SetThemeModeUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(mode: ThemeMode) {
        store.setThemeMode(mode)
    }
}
