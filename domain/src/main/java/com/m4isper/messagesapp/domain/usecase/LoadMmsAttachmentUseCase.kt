package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.repository.MmsAttachmentLoader

/** Читает и при необходимости сжимает выбранный файл для вложения MMS. */
class LoadMmsAttachmentUseCase(
    private val loader: MmsAttachmentLoader,
) {
    suspend operator fun invoke(
        uri: String,
        quality: MmsQuality = MmsQuality.STANDARD,
    ): MmsAttachmentLoad = loader.load(uri, quality)
}
