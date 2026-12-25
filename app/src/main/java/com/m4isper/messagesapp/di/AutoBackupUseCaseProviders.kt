package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.AutoBackupHistoryStore
import com.m4isper.messagesapp.domain.repository.AutoBackupStorage
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.CollectBackupPreferencesUseCase
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveAutoBackupHistoryUseCase
import com.m4isper.messagesapp.domain.usecase.RestoreLatestAutoBackupUseCase
import com.m4isper.messagesapp.domain.usecase.RunAutoBackupUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupFolderUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupIntervalUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupPasswordUseCase
import dev.zacsweers.metro.Provides

// Автобэкап по расписанию: отдельная группа, чтобы не превышать лимит функций
// на интерфейс провайдеров.
interface AutoBackupUseCaseProviders {
    @Provides
    fun provideRunAutoBackupUseCase(
        settingsStore: SettingsStore,
        repository: ConversationRepository,
        storage: AutoBackupStorage,
        preferences: CollectBackupPreferencesUseCase,
        history: AutoBackupHistoryStore,
    ): RunAutoBackupUseCase = RunAutoBackupUseCase(settingsStore, repository, storage, preferences, history)

    @Provides
    fun provideObserveAutoBackupHistoryUseCase(history: AutoBackupHistoryStore): ObserveAutoBackupHistoryUseCase =
        ObserveAutoBackupHistoryUseCase(history)

    @Provides
    fun provideRestoreLatestAutoBackupUseCase(
        settingsStore: SettingsStore,
        storage: AutoBackupStorage,
        importBackup: ImportBackupUseCase,
    ): RestoreLatestAutoBackupUseCase = RestoreLatestAutoBackupUseCase(settingsStore, storage, importBackup)

    @Provides
    fun provideSetAutoBackupIntervalUseCase(store: SettingsStore): SetAutoBackupIntervalUseCase =
        SetAutoBackupIntervalUseCase(store)

    @Provides
    fun provideSetAutoBackupFolderUseCase(store: SettingsStore): SetAutoBackupFolderUseCase =
        SetAutoBackupFolderUseCase(store)

    @Provides
    fun provideSetAutoBackupPasswordUseCase(store: SettingsStore): SetAutoBackupPasswordUseCase =
        SetAutoBackupPasswordUseCase(store)
}
