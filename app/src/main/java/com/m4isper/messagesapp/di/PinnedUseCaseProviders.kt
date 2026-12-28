package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.PinnedMessageStore
import com.m4isper.messagesapp.domain.usecase.ObservePinnedKeysUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessagePinnedUseCase
import dev.zacsweers.metro.Provides

// Закреплённые сообщения чатов: отдельная группа провайдеров.
interface PinnedUseCaseProviders {
    @Provides
    fun provideObservePinnedKeysUseCase(store: PinnedMessageStore): ObservePinnedKeysUseCase =
        ObservePinnedKeysUseCase(store)

    @Provides
    fun provideSetMessagePinnedUseCase(store: PinnedMessageStore): SetMessagePinnedUseCase =
        SetMessagePinnedUseCase(store)
}
