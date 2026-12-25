package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.AutoReplyHistory
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.AutoReplyUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoReplyUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationAutoReplyTextUseCase
import dev.zacsweers.metro.Provides

// Автоответ на входящие SMS и MMS: use case отправки и настройки порогов.
interface AutoReplyUseCaseProviders {
    @Provides
    fun provideAutoReplyUseCase(
        settingsStore: SettingsStore,
        history: AutoReplyHistory,
        sender: MessageSender,
        flagsStore: ConversationFlagsStore,
    ): AutoReplyUseCase = AutoReplyUseCase(settingsStore, history, sender, flagsStore)

    @Provides
    fun provideSetAutoReplyUseCase(store: SettingsStore): SetAutoReplyUseCase = SetAutoReplyUseCase(store)

    @Provides
    fun provideSetConversationAutoReplyTextUseCase(
        store: ConversationFlagsStore,
    ): SetConversationAutoReplyTextUseCase = SetConversationAutoReplyTextUseCase(store)
}
