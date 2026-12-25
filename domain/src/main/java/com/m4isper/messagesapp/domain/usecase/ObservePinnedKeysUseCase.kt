package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.PinnedMessageStore
import kotlinx.coroutines.flow.Flow

/** Ключи закреплённых сообщений: сначала самые свежие. */
class ObservePinnedKeysUseCase(
    private val store: PinnedMessageStore,
) {
    operator fun invoke(): Flow<List<String>> = store.observePinnedKeys()
}
