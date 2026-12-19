package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.repository.SettingsStore
import kotlinx.coroutines.flow.Flow

class ObserveSettingsUseCase(
    private val store: SettingsStore,
) {
    operator fun invoke(): Flow<AppSettings> = store.observeSettings()
}
