package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.BlockStore
import kotlinx.coroutines.flow.Flow

class ObserveBlockedKeywordsUseCase(
    private val store: BlockStore,
) {
    operator fun invoke(): Flow<Set<String>> = store.observeBlockedKeywords()
}
