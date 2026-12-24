package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Включает или выключает автоудаление входящих SMS с кодами подтверждения. */
class SetAutoDeleteOtpUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(enabled: Boolean) = store.setAutoDeleteOtp(enabled)
}
