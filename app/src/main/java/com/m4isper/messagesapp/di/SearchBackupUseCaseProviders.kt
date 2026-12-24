package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ContactsRepository
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.SavedSearchStore
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupXmlUseCase
import com.m4isper.messagesapp.domain.usecase.BuildTextExportUseCase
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
    fun provideSearchMessagesUseCase(repository: ConversationRepository): SearchMessagesUseCase =
        SearchMessagesUseCase(repository)

    @Provides
    fun provideBuildBackupJsonUseCase(repository: ConversationRepository): BuildBackupJsonUseCase =
        BuildBackupJsonUseCase(repository)

    @Provides
    fun provideBuildBackupXmlUseCase(repository: ConversationRepository): BuildBackupXmlUseCase =
        BuildBackupXmlUseCase(repository)

    @Provides
    fun provideBuildTextExportUseCase(repository: ConversationRepository): BuildTextExportUseCase =
        BuildTextExportUseCase(repository)

    @Provides
    fun provideImportBackupUseCase(repository: ConversationRepository): ImportBackupUseCase =
        ImportBackupUseCase(repository)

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
