package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.StarredStore
import com.m4isper.messagesapp.domain.usecase.ObserveStarredKeysUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessageStarredUseCase
import dev.zacsweers.metro.Provides

// Избранные сообщения (звёздочка): отдельная группа провайдеров.
interface StarredUseCaseProviders {
    @Provides
    fun provideSetMessageStarredUseCase(store: StarredStore): SetMessageStarredUseCase = SetMessageStarredUseCase(store)

    @Provides
    fun provideObserveStarredKeysUseCase(store: StarredStore): ObserveStarredKeysUseCase =
        ObserveStarredKeysUseCase(store)

    @Provides
    fun provideObserveStarredMessagesUseCase(
        store: StarredStore,
        repository: ConversationRepository,
    ): ObserveStarredMessagesUseCase = ObserveStarredMessagesUseCase(store, repository)
}
