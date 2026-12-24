package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore

/** Включает или выключает вибрацию уведомлений диалога. */
class SetConversationVibrationUseCase(
    private val store: ConversationFlagsStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        enabled: Boolean,
    ) = store.setVibration(threadId, enabled)
}
