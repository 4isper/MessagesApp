package com.m4isper.messagesapp.presentation.security

import android.content.Context
import androidx.biometric.BiometricManager

/**
 * Биометрия доступна: на устройстве настроены отпечаток или лицо.
 * PIN-хэш остаётся корнем доверия — биометрия только снимает блокировку экрана.
 */
internal fun biometricsAvailable(context: Context): Boolean =
    BiometricManager
        .from(context)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
        BiometricManager.BIOMETRIC_SUCCESS
