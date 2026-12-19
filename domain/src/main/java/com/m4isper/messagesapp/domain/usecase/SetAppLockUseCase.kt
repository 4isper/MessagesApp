package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SecurityStore
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.domain.security.isValidPin

/** Включает защиту с новым PIN или выключает её вместе с очисткой хэша. */
class SetAppLockUseCase(
    private val store: SecurityStore,
) {
    suspend operator fun invoke(
        enabled: Boolean,
        pin: String = "",
    ) {
        if (enabled) {
            if (!isValidPin(pin)) return
            store.setAppLock(enabled = true, pinHash = hashPin(pin))
        } else {
            store.setAppLock(enabled = false, pinHash = "")
        }
    }
}
