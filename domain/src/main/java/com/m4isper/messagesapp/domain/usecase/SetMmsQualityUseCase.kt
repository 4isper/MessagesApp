package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Сохраняет выбранный пресет сжатия фото для исходящих MMS. */
class SetMmsQualityUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(quality: MmsQuality) = store.setMmsQuality(quality)
}
