package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.BlockStore

/** Входящее скрыто, если заблокирован номер или в тексте есть запрещённое слово. */
class IsMessageBlockedUseCase(
    private val store: BlockStore,
) {
    suspend operator fun invoke(
        address: String,
        body: String,
    ): Boolean = store.isBlocked(address) || store.isKeywordBlocked(body)
}
