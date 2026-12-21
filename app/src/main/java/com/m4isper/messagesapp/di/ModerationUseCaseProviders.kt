package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ArchiveStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.usecase.BlockAddressUseCase
import com.m4isper.messagesapp.domain.usecase.BlockConversationUseCase
import com.m4isper.messagesapp.domain.usecase.IsAddressBlockedUseCase
import com.m4isper.messagesapp.domain.usecase.IsMessageBlockedUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveBlockedAddressesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveBlockedKeywordsUseCase
import com.m4isper.messagesapp.domain.usecase.SetBlockedKeywordsUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import com.m4isper.messagesapp.domain.usecase.UnblockAddressUseCase
import dev.zacsweers.metro.Provides

// Use cases архива и блокировки: вынесены из UseCaseProviders, чтобы не превышать
// лимит функций на интерфейс в detekt. Собираются так же — composition root'ом.
interface ModerationUseCaseProviders {
    @Provides
    fun provideSetConversationArchivedUseCase(store: ArchiveStore): SetConversationArchivedUseCase =
        SetConversationArchivedUseCase(store)

    @Provides
    fun provideBlockConversationUseCase(store: BlockStore): BlockConversationUseCase = BlockConversationUseCase(store)

    @Provides
    fun provideBlockAddressUseCase(store: BlockStore): BlockAddressUseCase = BlockAddressUseCase(store)

    @Provides
    fun provideUnblockAddressUseCase(store: BlockStore): UnblockAddressUseCase = UnblockAddressUseCase(store)

    @Provides
    fun provideObserveBlockedAddressesUseCase(store: BlockStore): ObserveBlockedAddressesUseCase =
        ObserveBlockedAddressesUseCase(store)

    @Provides
    fun provideIsAddressBlockedUseCase(store: BlockStore): IsAddressBlockedUseCase = IsAddressBlockedUseCase(store)

    @Provides
    fun provideIsMessageBlockedUseCase(store: BlockStore): IsMessageBlockedUseCase = IsMessageBlockedUseCase(store)

    @Provides
    fun provideObserveBlockedKeywordsUseCase(store: BlockStore): ObserveBlockedKeywordsUseCase =
        ObserveBlockedKeywordsUseCase(store)

    @Provides
    fun provideSetBlockedKeywordsUseCase(store: BlockStore): SetBlockedKeywordsUseCase =
        SetBlockedKeywordsUseCase(store)
}
