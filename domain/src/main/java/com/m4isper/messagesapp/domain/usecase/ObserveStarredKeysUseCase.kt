package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.StarredStore
import kotlinx.coroutines.flow.Flow

/** Ключи избранных сообщений: меняются сразу после звёздочки в чате или на экране избранного. */
class ObserveStarredKeysUseCase(
    private val store: StarredStore,
) {
    operator fun invoke(): Flow<Set<String>> = store.observeStarredKeys()
}
