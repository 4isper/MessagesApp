package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.MediaItem
import com.m4isper.messagesapp.domain.repository.MediaRepository

/** Загружает вложения MMS всех чатов, новые сверху. */
class LoadMediaUseCase(
    private val repository: MediaRepository,
) {
    suspend operator fun invoke(): List<MediaItem> = repository.loadMedia()
}
