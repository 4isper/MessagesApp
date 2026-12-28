package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Включает или выключает автоматический повтор неудачной отправки SMS и MMS. */
class SetAutoRetryFailedUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(enabled: Boolean) = store.setAutoRetryFailed(enabled)
}
