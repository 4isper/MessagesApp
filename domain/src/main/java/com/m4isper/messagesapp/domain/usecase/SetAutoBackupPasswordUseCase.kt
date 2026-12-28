package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Пароль шифрования автокопий: пустая строка выключает шифрование. */
class SetAutoBackupPasswordUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(password: String) {
        store.setAutoBackupPassword(password)
    }
}
