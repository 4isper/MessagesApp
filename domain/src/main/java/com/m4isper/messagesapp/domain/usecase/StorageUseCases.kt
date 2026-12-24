package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.PhotoCompressionResult
import com.m4isper.messagesapp.domain.model.StorageUsage
import com.m4isper.messagesapp.domain.repository.StorageRepository

class LoadStorageUsageUseCase(
    private val repository: StorageRepository,
) {
    suspend operator fun invoke(): StorageUsage = repository.loadUsage()
}

class DeleteAllMessagesUseCase(
    private val repository: StorageRepository,
) {
    suspend operator fun invoke(): Boolean = repository.deleteAllMessages()
}

class DeleteMmsAttachmentsUseCase(
    private val repository: StorageRepository,
) {
    suspend operator fun invoke(): Boolean = repository.deleteMmsAttachments()
}

/** Пакетное пережатие фото MMS в JPEG выбранного пресета. */
class CompressMmsPhotosUseCase(
    private val repository: StorageRepository,
) {
    suspend operator fun invoke(quality: MmsQuality): PhotoCompressionResult = repository.compressMmsPhotos(quality)
}
