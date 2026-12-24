package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.usecase.SetConversationSoundUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationVibrationUseCase
import dev.zacsweers.metro.Provides

// Звук и вибрация уведомлений по диалогам: отдельная группа, чтобы не превышать
// лимит функций на интерфейс провайдеров.
interface ConversationStyleUseCaseProviders {
    @Provides
    fun provideSetConversationSoundUseCase(store: ConversationFlagsStore): SetConversationSoundUseCase =
        SetConversationSoundUseCase(store)

    @Provides
    fun provideSetConversationVibrationUseCase(store: ConversationFlagsStore): SetConversationVibrationUseCase =
        SetConversationVibrationUseCase(store)
}
