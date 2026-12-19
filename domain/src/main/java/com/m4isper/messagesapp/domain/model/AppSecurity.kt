package com.m4isper.messagesapp.domain.model

/** Локальная защита приложения: PIN при запуске и запрет скриншотов/превью. */
data class AppSecurity(
    val appLockEnabled: Boolean = false,
    val pinHash: String = "",
    val secureWindow: Boolean = false,
    /** Разрешить разблокировку отпечатком или лицом, когда она доступна на устройстве. */
    val appLockBiometrics: Boolean = false,
)
