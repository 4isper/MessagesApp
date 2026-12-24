package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ArchiveRulesStore
import com.m4isper.messagesapp.domain.usecase.ObserveArchiveRulesUseCase
import com.m4isper.messagesapp.domain.usecase.SetArchiveRulesUseCase
import com.m4isper.messagesapp.domain.usecase.ShouldArchiveIncomingUseCase
import dev.zacsweers.metro.Provides

// Правила автоматической архивации входящих сообщений.
interface ArchiveRulesUseCaseProviders {
    @Provides
    fun provideObserveArchiveRulesUseCase(store: ArchiveRulesStore): ObserveArchiveRulesUseCase =
        ObserveArchiveRulesUseCase(store)

    @Provides
    fun provideSetArchiveRulesUseCase(store: ArchiveRulesStore): SetArchiveRulesUseCase = SetArchiveRulesUseCase(store)

    @Provides
    fun provideShouldArchiveIncomingUseCase(store: ArchiveRulesStore): ShouldArchiveIncomingUseCase =
        ShouldArchiveIncomingUseCase(store)
}
