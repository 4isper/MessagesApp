package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationCustomizationsUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationCustomizationUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSoundUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationVibrationUseCase
import dev.zacsweers.metro.Provides

// Звук, вибрация и замок уведомлений по диалогам: отдельная группа, чтобы не превышать
// лимит функций на интерфейс провайдеров.
interface ConversationStyleUseCaseProviders {
    @Provides
    fun provideSetConversationSoundUseCase(store: ConversationFlagsStore): SetConversationSoundUseCase =
        SetConversationSoundUseCase(store)

    @Provides
    fun provideSetConversationVibrationUseCase(store: ConversationFlagsStore): SetConversationVibrationUseCase =
        SetConversationVibrationUseCase(store)

    @Provides
    fun provideSetConversationLockUseCase(store: ConversationFlagsStore): SetConversationLockUseCase =
        SetConversationLockUseCase(store)

    @Provides
    fun provideSetConversationMutedUntilUseCase(store: ConversationFlagsStore): SetConversationMutedUntilUseCase =
        SetConversationMutedUntilUseCase(store)

    @Provides
    fun provideSetConversationSnoozedUntilUseCase(store: ConversationFlagsStore): SetConversationSnoozedUntilUseCase =
        SetConversationSnoozedUntilUseCase(store)

    @Provides
    fun provideClearConversationSnoozeUseCase(store: ConversationFlagsStore): ClearConversationSnoozeUseCase =
        ClearConversationSnoozeUseCase(store)

    @Provides
    fun provideObserveConversationCustomizationsUseCase(
        store: ConversationCustomizationStore,
    ): ObserveConversationCustomizationsUseCase = ObserveConversationCustomizationsUseCase(store)

    @Provides
    fun provideSetConversationCustomizationUseCase(
        store: ConversationCustomizationStore,
    ): SetConversationCustomizationUseCase = SetConversationCustomizationUseCase(store)
}
