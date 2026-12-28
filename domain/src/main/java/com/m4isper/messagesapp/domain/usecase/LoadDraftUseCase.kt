package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.DraftStore

class LoadDraftUseCase(
    private val store: DraftStore,
) {
    suspend operator fun invoke(key: String): String = store.load(key)
}
