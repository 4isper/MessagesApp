package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ArchiveRulesStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.ChatFolderStore
import com.m4isper.messagesapp.domain.repository.ContactsRepository
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.ForwardRulesStore
import com.m4isper.messagesapp.domain.repository.SavedSearchStore
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.repository.SpamStore
import com.m4isper.messagesapp.domain.repository.StarredStore
import com.m4isper.messagesapp.domain.repository.TemplatesStore
import com.m4isper.messagesapp.domain.usecase.ApplyBackupPreferencesUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupXmlUseCase
import com.m4isper.messagesapp.domain.usecase.BuildTextExportUseCase
import com.m4isper.messagesapp.domain.usecase.CollectBackupPreferencesUseCase
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.LoadPhoneContactsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSavedSearchesUseCase
import com.m4isper.messagesapp.domain.usecase.RemoveSavedSearchUseCase
import com.m4isper.messagesapp.domain.usecase.SaveSearchUseCase
import com.m4isper.messagesapp.domain.usecase.SearchMessagesUseCase
import dev.zacsweers.metro.Provides

// Поиск по истории и локальный экспорт: отдельная группа, чтобы не разрастался
// интерфейс провайдеров.
interface SearchBackupUseCaseProviders {
    @Provides
    fun provideSearchMessagesUseCase(
        repository: ConversationRepository,
        starredStore: StarredStore,
    ): SearchMessagesUseCase = SearchMessagesUseCase(repository, starredStore)

    @Provides
    fun provideCollectBackupPreferencesUseCase(
        settingsStore: SettingsStore,
        templatesStore: TemplatesStore,
        spamStore: SpamStore,
        archiveRulesStore: ArchiveRulesStore,
        blockStore: BlockStore,
        forwardRulesStore: ForwardRulesStore,
        chatFolderStore: ChatFolderStore,
        flagsStore: ConversationFlagsStore,
        customizationStore: ConversationCustomizationStore,
        conversations: ConversationRepository,
    ): CollectBackupPreferencesUseCase =
        CollectBackupPreferencesUseCase(
            settingsStore = settingsStore,
            templatesStore = templatesStore,
            spamStore = spamStore,
            archiveRulesStore = archiveRulesStore,
            blockStore = blockStore,
            forwardRulesStore = forwardRulesStore,
            chatFolderStore = chatFolderStore,
            flagsStore = flagsStore,
            customizationStore = customizationStore,
            conversations = conversations,
        )

    @Provides
    fun provideApplyBackupPreferencesUseCase(
        settingsStore: SettingsStore,
        templatesStore: TemplatesStore,
        spamStore: SpamStore,
        archiveRulesStore: ArchiveRulesStore,
        blockStore: BlockStore,
        forwardRulesStore: ForwardRulesStore,
        chatFolderStore: ChatFolderStore,
        flagsStore: ConversationFlagsStore,
        customizationStore: ConversationCustomizationStore,
        conversations: ConversationRepository,
    ): ApplyBackupPreferencesUseCase =
        ApplyBackupPreferencesUseCase(
            settingsStore = settingsStore,
            templatesStore = templatesStore,
            spamStore = spamStore,
            archiveRulesStore = archiveRulesStore,
            blockStore = blockStore,
            forwardRulesStore = forwardRulesStore,
            chatFolderStore = chatFolderStore,
            flagsStore = flagsStore,
            customizationStore = customizationStore,
            conversationsRepository = conversations,
        )

    @Provides
    fun provideBuildBackupJsonUseCase(
        repository: ConversationRepository,
        collectPreferences: CollectBackupPreferencesUseCase,
    ): BuildBackupJsonUseCase = BuildBackupJsonUseCase(repository, collectPreferences)

    @Provides
    fun provideBuildBackupXmlUseCase(repository: ConversationRepository): BuildBackupXmlUseCase =
        BuildBackupXmlUseCase(repository)

    @Provides
    fun provideBuildTextExportUseCase(repository: ConversationRepository): BuildTextExportUseCase =
        BuildTextExportUseCase(repository)

    @Provides
    fun provideImportBackupUseCase(
        repository: ConversationRepository,
        applyPreferences: ApplyBackupPreferencesUseCase,
    ): ImportBackupUseCase = ImportBackupUseCase(repository, applyPreferences)

    @Provides
    fun provideLoadPhoneContactsUseCase(repository: ContactsRepository): LoadPhoneContactsUseCase =
        LoadPhoneContactsUseCase(repository)

    @Provides
    fun provideObserveSavedSearchesUseCase(store: SavedSearchStore): ObserveSavedSearchesUseCase =
        ObserveSavedSearchesUseCase(store)

    @Provides
    fun provideSaveSearchUseCase(store: SavedSearchStore): SaveSearchUseCase = SaveSearchUseCase(store)

    @Provides
    fun provideRemoveSavedSearchUseCase(store: SavedSearchStore): RemoveSavedSearchUseCase =
        RemoveSavedSearchUseCase(store)
}
