package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Звук и вибрация уведомлений для входящих на конкретную SIM. */
class SetSimNotificationUseCase(
    private val store: SettingsStore,
) {
    suspend fun setSoundUri(
        subscriptionId: Int,
        uri: String?,
    ) = store.setSimSoundUri(subscriptionId, uri)

    suspend fun setVibration(
        subscriptionId: Int,
        enabled: Boolean,
    ) = store.setSimVibration(subscriptionId, enabled)
}
