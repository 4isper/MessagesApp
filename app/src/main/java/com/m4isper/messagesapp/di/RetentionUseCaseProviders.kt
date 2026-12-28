package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.SetAutoDeleteOtpUseCase
import com.m4isper.messagesapp.domain.usecase.SetMmsQualityUseCase
import com.m4isper.messagesapp.domain.usecase.SetRetentionDaysUseCase
import dev.zacsweers.metro.Provides

// Срок хранения и автоудаление кодов: отдельная группа, чтобы не превышать
// лимит функций на интерфейс провайдеров.
interface RetentionUseCaseProviders {
    @Provides
    fun provideSetRetentionDaysUseCase(store: SettingsStore): SetRetentionDaysUseCase = SetRetentionDaysUseCase(store)

    @Provides
    fun provideSetAutoDeleteOtpUseCase(store: SettingsStore): SetAutoDeleteOtpUseCase = SetAutoDeleteOtpUseCase(store)

    @Provides
    fun provideSetMmsQualityUseCase(store: SettingsStore): SetMmsQualityUseCase = SetMmsQualityUseCase(store)
}
