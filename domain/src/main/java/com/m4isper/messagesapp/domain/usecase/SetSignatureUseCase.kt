package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.MessageSignature
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Подпись исходящих SMS и MMS: включение и текст. */
class SetSignatureUseCase(
    private val store: SettingsStore,
) {
    suspend fun setEnabled(enabled: Boolean) = store.setSignatureEnabled(enabled)

    suspend fun setText(text: String) = store.setSignatureText(MessageSignature.normalize(text))
}
