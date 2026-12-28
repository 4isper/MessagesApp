package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SecurityStore

class SetSecureWindowUseCase(
    private val store: SecurityStore,
) {
    suspend operator fun invoke(enabled: Boolean) = store.setSecureWindow(enabled)
}
