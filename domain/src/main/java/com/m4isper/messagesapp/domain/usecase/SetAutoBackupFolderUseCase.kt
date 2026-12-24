package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Папка SAF для автокопий: пустая строка — папка не выбрана. */
class SetAutoBackupFolderUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(uri: String) {
        store.setAutoBackupFolderUri(uri.trim())
    }
}
