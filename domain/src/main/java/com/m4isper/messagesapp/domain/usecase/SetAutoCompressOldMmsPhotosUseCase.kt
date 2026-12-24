package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Включает или выключает ежедневное автоматическое сжатие старых фото MMS. */
class SetAutoCompressOldMmsPhotosUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(enabled: Boolean) = store.setAutoCompressOldMmsPhotos(enabled)
}
