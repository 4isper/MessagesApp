package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.SpamStore
import com.m4isper.messagesapp.domain.usecase.IsSpamMessageUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSpamRulesUseCase
import com.m4isper.messagesapp.domain.usecase.SetSpamAddressUseCase
import com.m4isper.messagesapp.domain.usecase.SetSpamRulesUseCase
import dev.zacsweers.metro.Provides

// Use cases папки «Спам»: фильтрация входящих, ручные пометки и правила.
interface SpamUseCaseProviders {
    @Provides
    fun provideIsSpamMessageUseCase(store: SpamStore): IsSpamMessageUseCase = IsSpamMessageUseCase(store)

    @Provides
    fun provideSetSpamAddressUseCase(store: SpamStore): SetSpamAddressUseCase = SetSpamAddressUseCase(store)

    @Provides
    fun provideObserveSpamRulesUseCase(store: SpamStore): ObserveSpamRulesUseCase = ObserveSpamRulesUseCase(store)

    @Provides
    fun provideSetSpamRulesUseCase(store: SpamStore): SetSpamRulesUseCase = SetSpamRulesUseCase(store)
}
