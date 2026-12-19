package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.SecurityStore
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetSecureWindowUseCase
import dev.zacsweers.metro.Provides

interface SecurityUseCaseProviders {
    @Provides
    fun provideObserveSecurityUseCase(store: SecurityStore): ObserveSecurityUseCase = ObserveSecurityUseCase(store)

    @Provides
    fun provideSetAppLockUseCase(store: SecurityStore): SetAppLockUseCase = SetAppLockUseCase(store)

    @Provides
    fun provideSetSecureWindowUseCase(store: SecurityStore): SetSecureWindowUseCase = SetSecureWindowUseCase(store)
}
