package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.StarredStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/** Избранные сообщения целиком, новые сверху; удалённые из провайдера просто не попадают в список. */
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveStarredMessagesUseCase(
    private val store: StarredStore,
    private val repository: ConversationRepository,
) {
    operator fun invoke(): Flow<List<SearchMessageHit>> =
        store.observeStarredKeys().flatMapLatest { keys ->
            if (keys.isEmpty()) {
                flowOf(emptyList())
            } else {
                flow { emit(repository.loadMessagesByKeys(keys)) }
            }
        }
}
