package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.MmsAttachmentLoader
import com.m4isper.messagesapp.domain.repository.MmsSender
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.LoadMmsAttachmentUseCase
import com.m4isper.messagesapp.domain.usecase.SendMmsUseCase
import dev.zacsweers.metro.Provides

// Сборка use cases отправки MMS: вынесена из UseCaseProviders ради лимита функций.
interface MmsUseCaseProviders {
    @Provides
    fun provideSendMmsUseCase(
        sender: MmsSender,
        store: SettingsStore,
    ): SendMmsUseCase = SendMmsUseCase(sender, store)

    @Provides
    fun provideLoadMmsAttachmentUseCase(loader: MmsAttachmentLoader): LoadMmsAttachmentUseCase =
        LoadMmsAttachmentUseCase(loader)
}
