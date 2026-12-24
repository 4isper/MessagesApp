package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ChatFolderStore
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.DraftStore
import com.m4isper.messagesapp.domain.repository.ForwardRulesStore
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.MmsSender
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.repository.SimChoiceStore
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.ForwardIncomingUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveForwardRulesUseCase
import com.m4isper.messagesapp.domain.usecase.PruneOrphanChatDataUseCase
import com.m4isper.messagesapp.domain.usecase.SetAccentColorUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoCompressOldMmsPhotosUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoRetryFailedUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.SetForwardRulesUseCase
import dev.zacsweers.metro.Provides

// Автоповтор, акцент, пересылка входящих и обслуживание локальных данных чатов.
interface MaintenanceUseCaseProviders {
    @Provides
    fun provideSetAutoRetryFailedUseCase(store: SettingsStore): SetAutoRetryFailedUseCase =
        SetAutoRetryFailedUseCase(store)

    @Provides
    fun provideSetAccentColorUseCase(store: SettingsStore): SetAccentColorUseCase = SetAccentColorUseCase(store)

    @Provides
    fun provideSetAutoCompressOldMmsPhotosUseCase(store: SettingsStore): SetAutoCompressOldMmsPhotosUseCase =
        SetAutoCompressOldMmsPhotosUseCase(store)

    @Provides
    fun provideObserveForwardRulesUseCase(store: ForwardRulesStore): ObserveForwardRulesUseCase =
        ObserveForwardRulesUseCase(store)

    @Provides
    fun provideSetForwardRulesUseCase(store: ForwardRulesStore): SetForwardRulesUseCase = SetForwardRulesUseCase(store)

    @Provides
    fun provideForwardIncomingUseCase(
        store: ForwardRulesStore,
        sender: MessageSender,
        mmsSender: MmsSender,
    ): ForwardIncomingUseCase = ForwardIncomingUseCase(store, sender, mmsSender)

    @Provides
    fun provideObserveChatFoldersUseCase(store: ChatFolderStore): ObserveChatFoldersUseCase =
        ObserveChatFoldersUseCase(store)

    @Provides
    fun provideSetChatFoldersUseCase(store: ChatFolderStore): SetChatFoldersUseCase = SetChatFoldersUseCase(store)

    @Provides
    fun providePruneOrphanChatDataUseCase(
        conversations: ConversationRepository,
        flagsStore: ConversationFlagsStore,
        customizationStore: ConversationCustomizationStore,
        draftStore: DraftStore,
        simChoiceStore: SimChoiceStore,
        trash: TrashRepository,
        chatFolderStore: ChatFolderStore,
    ): PruneOrphanChatDataUseCase =
        PruneOrphanChatDataUseCase(
            conversations = conversations,
            flagsStore = flagsStore,
            customizationStore = customizationStore,
            draftStore = draftStore,
            simChoiceStore = simChoiceStore,
            trash = trash,
            chatFolderStore = chatFolderStore,
        )
}
