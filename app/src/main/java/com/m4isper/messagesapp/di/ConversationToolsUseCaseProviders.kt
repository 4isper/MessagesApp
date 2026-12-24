package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore
import com.m4isper.messagesapp.domain.repository.TemplatesStore
import com.m4isper.messagesapp.domain.usecase.AddScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.AddTemplateUseCase
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationUnreadUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationFlagsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveTemplatesUseCase
import com.m4isper.messagesapp.domain.usecase.RemoveTemplateUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationPinnedUseCase
import com.m4isper.messagesapp.domain.usecase.UpdateScheduledMessageUseCase
import dev.zacsweers.metro.Provides

// Закрепление/беззвучие, непрочитанные, шаблоны и отложенные SMS:
// отдельный интерфейс, чтобы не превышать лимит функций на интерфейс в detekt.
interface ConversationToolsUseCaseProviders {
    @Provides
    fun provideSetConversationPinnedUseCase(store: ConversationFlagsStore): SetConversationPinnedUseCase =
        SetConversationPinnedUseCase(store)

    @Provides
    fun provideSetConversationMutedUseCase(store: ConversationFlagsStore): SetConversationMutedUseCase =
        SetConversationMutedUseCase(store)

    @Provides
    fun provideObserveConversationFlagsUseCase(store: ConversationFlagsStore): ObserveConversationFlagsUseCase =
        ObserveConversationFlagsUseCase(store)

    @Provides
    fun provideMarkConversationUnreadUseCase(repository: ConversationRepository): MarkConversationUnreadUseCase =
        MarkConversationUnreadUseCase(repository)

    @Provides
    fun provideObserveTemplatesUseCase(store: TemplatesStore): ObserveTemplatesUseCase = ObserveTemplatesUseCase(store)

    @Provides
    fun provideAddTemplateUseCase(store: TemplatesStore): AddTemplateUseCase = AddTemplateUseCase(store)

    @Provides
    fun provideRemoveTemplateUseCase(store: TemplatesStore): RemoveTemplateUseCase = RemoveTemplateUseCase(store)

    @Provides
    fun provideObserveScheduledMessagesUseCase(store: ScheduledMessageStore): ObserveScheduledMessagesUseCase =
        ObserveScheduledMessagesUseCase(store)

    @Provides
    fun provideAddScheduledMessageUseCase(store: ScheduledMessageStore): AddScheduledMessageUseCase =
        AddScheduledMessageUseCase(store)

    @Provides
    fun provideCancelScheduledMessageUseCase(store: ScheduledMessageStore): CancelScheduledMessageUseCase =
        CancelScheduledMessageUseCase(store)

    @Provides
    fun provideUpdateScheduledMessageUseCase(store: ScheduledMessageStore): UpdateScheduledMessageUseCase =
        UpdateScheduledMessageUseCase(store)
}
