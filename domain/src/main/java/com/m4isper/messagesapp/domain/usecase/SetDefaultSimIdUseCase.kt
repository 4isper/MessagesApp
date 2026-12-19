package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

/** SIM по умолчанию для новых диалогов: `null` — системная SIM. */
class SetDefaultSimIdUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(subscriptionId: Int?) {
        store.setDefaultSimId(subscriptionId)
    }
}
