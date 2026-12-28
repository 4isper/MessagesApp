package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.SecurityStore
import com.m4isper.messagesapp.domain.usecase.ChangeAppLockPinUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockBiometricsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetHideNotificationPreviewsUseCase
import com.m4isper.messagesapp.domain.usecase.SetLockTimeoutUseCase
import com.m4isper.messagesapp.domain.usecase.SetSecureWindowUseCase
import dev.zacsweers.metro.Provides

interface SecurityUseCaseProviders {
    @Provides
    fun provideObserveSecurityUseCase(store: SecurityStore): ObserveSecurityUseCase = ObserveSecurityUseCase(store)

    @Provides
    fun provideSetAppLockUseCase(
        store: SecurityStore,
        flagsStore: ConversationFlagsStore,
    ): SetAppLockUseCase = SetAppLockUseCase(store, flagsStore)

    @Provides
    fun provideSetSecureWindowUseCase(store: SecurityStore): SetSecureWindowUseCase = SetSecureWindowUseCase(store)

    @Provides
    fun provideSetAppLockBiometricsUseCase(store: SecurityStore): SetAppLockBiometricsUseCase =
        SetAppLockBiometricsUseCase(store)

    @Provides
    fun provideChangeAppLockPinUseCase(store: SecurityStore): ChangeAppLockPinUseCase = ChangeAppLockPinUseCase(store)

    @Provides
    fun provideSetLockTimeoutUseCase(store: SecurityStore): SetLockTimeoutUseCase = SetLockTimeoutUseCase(store)

    @Provides
    fun provideSetHideNotificationPreviewsUseCase(store: SecurityStore): SetHideNotificationPreviewsUseCase =
        SetHideNotificationPreviewsUseCase(store)
}
