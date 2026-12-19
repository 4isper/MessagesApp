package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.DraftStore

class ClearDraftUseCase(
    private val store: DraftStore,
) {
    suspend operator fun invoke(key: String) = store.clear(key)
}
