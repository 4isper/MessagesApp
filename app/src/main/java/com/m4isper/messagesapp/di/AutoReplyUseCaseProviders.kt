package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.AutoReplyHistory
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.AutoReplyUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoReplyUseCase
import dev.zacsweers.metro.Provides

// Автоответ на входящие SMS: use case отправки и настройки порогов.
interface AutoReplyUseCaseProviders {
    @Provides
    fun provideAutoReplyUseCase(
        settingsStore: SettingsStore,
        history: AutoReplyHistory,
        sender: MessageSender,
    ): AutoReplyUseCase = AutoReplyUseCase(settingsStore, history, sender)

    @Provides
    fun provideSetAutoReplyUseCase(store: SettingsStore): SetAutoReplyUseCase = SetAutoReplyUseCase(store)
}
