package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ArchiveStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.DraftStore
import com.m4isper.messagesapp.domain.repository.MessageRepository
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.MmsSender
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.repository.SpamStore
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.ClearDraftUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadDraftUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationReadUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.RetryMessageUseCase
import com.m4isper.messagesapp.domain.usecase.SaveDraftUseCase
import com.m4isper.messagesapp.domain.usecase.SendMessageUseCase
import dev.zacsweers.metro.Provides

// Сборка use cases: их создаёт composition root, а не фреймворк внедрения
// зависимостей в самом домене. Конструкторы use cases не знают про DI.
interface UseCaseProviders {
    @Provides
    fun provideObserveConversationListUseCase(
        conversations: ConversationRepository,
        archiveStore: ArchiveStore,
        blockStore: BlockStore,
        flagsStore: ConversationFlagsStore,
        spamStore: SpamStore,
        customizations: ConversationCustomizationStore,
    ): ObserveConversationListUseCase =
        ObserveConversationListUseCase(
            conversations = conversations,
            archiveStore = archiveStore,
            blockStore = blockStore,
            flagsStore = flagsStore,
            spamStore = spamStore,
            customizationStore = customizations,
        )

    @Provides
    fun provideObserveMessagesUseCase(repository: MessageRepository): ObserveMessagesUseCase =
        ObserveMessagesUseCase(repository)

    @Provides
    fun provideSendMessageUseCase(
        sender: MessageSender,
        store: SettingsStore,
    ): SendMessageUseCase = SendMessageUseCase(sender, store)

    @Provides
    fun provideRetryMessageUseCase(
        sender: MessageSender,
        mmsSender: MmsSender,
    ): RetryMessageUseCase = RetryMessageUseCase(sender, mmsSender)

    @Provides
    fun provideMarkConversationReadUseCase(repository: ConversationRepository): MarkConversationReadUseCase =
        MarkConversationReadUseCase(repository)

    @Provides
    fun provideDeleteMessageUseCase(repository: MessageRepository): DeleteMessageUseCase =
        DeleteMessageUseCase(repository)

    @Provides
    fun provideDeleteConversationUseCase(
        repository: ConversationRepository,
        trash: TrashRepository,
    ): DeleteConversationUseCase = DeleteConversationUseCase(repository, trash)

    @Provides
    fun provideLoadDraftUseCase(store: DraftStore): LoadDraftUseCase = LoadDraftUseCase(store)

    @Provides
    fun provideSaveDraftUseCase(store: DraftStore): SaveDraftUseCase = SaveDraftUseCase(store)

    @Provides
    fun provideClearDraftUseCase(store: DraftStore): ClearDraftUseCase = ClearDraftUseCase(store)

    @Provides
    fun provideObserveDraftsUseCase(store: DraftStore): ObserveDraftsUseCase = ObserveDraftsUseCase(store)
}
