package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Включает или выключает чистый чёрный фон (AMOLED) в тёмной теме. */
class SetAmoledBlackUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(enabled: Boolean) = store.setAmoledBlack(enabled)
}
