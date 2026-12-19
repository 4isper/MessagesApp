package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.DraftStore

/** Сохраняет черновик; пустой текст удаляет черновик, чтобы не копить мусор. */
class SaveDraftUseCase(
    private val store: DraftStore,
) {
    suspend operator fun invoke(
        key: String,
        text: String,
    ) {
        if (text.isBlank()) store.clear(key) else store.save(key, text)
    }
}
