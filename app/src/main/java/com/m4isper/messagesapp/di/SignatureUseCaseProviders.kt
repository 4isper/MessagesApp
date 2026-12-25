package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.SetSignatureUseCase
import dev.zacsweers.metro.Provides

// Подпись исходящих SMS и MMS: отдельная группа провайдеров ради лимита функций.
interface SignatureUseCaseProviders {
    @Provides
    fun provideSetSignatureUseCase(store: SettingsStore): SetSignatureUseCase = SetSignatureUseCase(store)
}
