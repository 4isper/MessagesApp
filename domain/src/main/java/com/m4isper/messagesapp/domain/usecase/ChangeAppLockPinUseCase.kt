package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SecurityStore
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.domain.security.isValidPin
import kotlinx.coroutines.flow.first

/**
 * Смена PIN при включённой блокировке: сначала проверяет текущий PIN,
 * затем сохраняет хэш нового. Возвращает `false`, если текущий PIN неверный.
 */
class ChangeAppLockPinUseCase(
    private val store: SecurityStore,
) {
    suspend operator fun invoke(
        currentPin: String,
        newPin: String,
    ): Boolean {
        val security = store.observeSecurity().first()
        val canChange =
            isValidPin(newPin) &&
                security.appLockEnabled &&
                isValidPin(currentPin) &&
                hashPin(currentPin) == security.pinHash
        if (canChange) store.setAppLock(enabled = true, pinHash = hashPin(newPin))
        return canChange
    }
}
