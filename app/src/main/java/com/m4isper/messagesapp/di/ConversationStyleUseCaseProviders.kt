package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationCustomizationsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAmoledBlackUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationAutoReplyUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationCustomizationUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationHidePreviewUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSoundUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationVibrationUseCase
import dev.zacsweers.metro.Provides

// Оформление диалогов и темы: звук, вибрация, замок, автоответ, превью, отложенность и AMOLED.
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
    fun provideSetConversationAutoReplyUseCase(store: ConversationFlagsStore): SetConversationAutoReplyUseCase =
        SetConversationAutoReplyUseCase(store)

    @Provides
    fun provideSetConversationHidePreviewUseCase(store: ConversationFlagsStore): SetConversationHidePreviewUseCase =
        SetConversationHidePreviewUseCase(store)

    @Provides
    fun provideSetAmoledBlackUseCase(store: SettingsStore): SetAmoledBlackUseCase = SetAmoledBlackUseCase(store)

    @Provides
    fun provideObserveConversationCustomizationsUseCase(
        store: ConversationCustomizationStore,
    ): ObserveConversationCustomizationsUseCase = ObserveConversationCustomizationsUseCase(store)

    @Provides
    fun provideSetConversationCustomizationUseCase(
        store: ConversationCustomizationStore,
    ): SetConversationCustomizationUseCase = SetConversationCustomizationUseCase(store)
}
