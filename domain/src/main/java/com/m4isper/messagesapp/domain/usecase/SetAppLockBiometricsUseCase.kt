package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SecurityStore

/** Включает или выключает разблокировку по биометрии для активного PIN-замка. */
class SetAppLockBiometricsUseCase(
    private val store: SecurityStore,
) {
    suspend operator fun invoke(enabled: Boolean) = store.setBiometrics(enabled)
}
