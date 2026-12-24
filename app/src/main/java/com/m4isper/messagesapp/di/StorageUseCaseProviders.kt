package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.StorageRepository
import com.m4isper.messagesapp.domain.usecase.DeleteAllMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteMmsAttachmentsUseCase
import com.m4isper.messagesapp.domain.usecase.LoadStorageUsageUseCase
import dev.zacsweers.metro.Provides

// Хранилище сообщений: сводка и очистка вложений/всех сообщений.
interface StorageUseCaseProviders {
    @Provides
    fun provideLoadStorageUsageUseCase(repository: StorageRepository): LoadStorageUsageUseCase =
        LoadStorageUsageUseCase(repository)

    @Provides
    fun provideDeleteAllMessagesUseCase(repository: StorageRepository): DeleteAllMessagesUseCase =
        DeleteAllMessagesUseCase(repository)

    @Provides
    fun provideDeleteMmsAttachmentsUseCase(repository: StorageRepository): DeleteMmsAttachmentsUseCase =
        DeleteMmsAttachmentsUseCase(repository)
}
