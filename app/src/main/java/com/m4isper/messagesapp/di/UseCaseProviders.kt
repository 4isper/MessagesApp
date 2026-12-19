package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.MessageRepository
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.usecase.MarkConversationReadUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SendMessageUseCase
import dev.zacsweers.metro.Provides

// Сборка use cases: их создаёт composition root, а не фреймворк внедрения
// зависимостей в самом домене. Конструкторы use cases не знают про DI.
interface UseCaseProviders {
    @Provides
    fun provideObserveConversationsUseCase(repository: ConversationRepository): ObserveConversationsUseCase =
        ObserveConversationsUseCase(repository)

    @Provides
    fun provideObserveMessagesUseCase(repository: MessageRepository): ObserveMessagesUseCase =
        ObserveMessagesUseCase(repository)

    @Provides
    fun provideSendMessageUseCase(sender: MessageSender): SendMessageUseCase = SendMessageUseCase(sender)

    @Provides
    fun provideMarkConversationReadUseCase(repository: ConversationRepository): MarkConversationReadUseCase =
        MarkConversationReadUseCase(repository)
}
