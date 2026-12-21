package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SecurityStore

class SetHideNotificationPreviewsUseCase(
    private val store: SecurityStore,
) {
    suspend operator fun invoke(enabled: Boolean) = store.setHideNotificationPreviews(enabled)
}
