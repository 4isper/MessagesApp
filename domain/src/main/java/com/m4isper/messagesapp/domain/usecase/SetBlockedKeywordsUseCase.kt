package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.BlockStore

class SetBlockedKeywordsUseCase(
    private val store: BlockStore,
) {
    suspend operator fun invoke(keywords: Set<String>) = store.setBlockedKeywords(keywords)
}
