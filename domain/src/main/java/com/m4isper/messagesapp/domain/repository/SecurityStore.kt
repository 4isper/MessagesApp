package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.AppSecurity
import kotlinx.coroutines.flow.Flow

interface SecurityStore {
    fun observeSecurity(): Flow<AppSecurity>

    suspend fun setAppLock(
        enabled: Boolean,
        pinHash: String,
    )

    suspend fun setSecureWindow(enabled: Boolean)

    /** Биометрия только снимает блокировку UI: PIN-хэш остаётся корнем доверия. */
    suspend fun setBiometrics(enabled: Boolean)
}
