package com.m4isper.messagesapp.presentation.security

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** FLAG_SECURE прячет содержимое из списка недавних приложений и блокирует скриншоты. */
@Composable
internal fun SecureWindowEffect(enabled: Boolean) {
    val view = LocalView.current
    LaunchedEffect(enabled) {
        val activity = view.context.findActivity() ?: return@LaunchedEffect
        if (enabled) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

/**
 * Уход приложения в фон снова запирает его: сразу при [timeoutSeconds] = 0
 * или по возвращении, если в фоне прошло не меньше таймаута.
 */
@Composable
internal fun LockOnBackground(
    enabled: Boolean,
    onLock: () -> Unit,
    timeoutSeconds: Int = 0,
) {
    val owner = LocalLifecycleOwner.current
    val currentOnLock by rememberUpdatedState(onLock)
    val currentTimeout by rememberUpdatedState(timeoutSeconds)
    DisposableEffect(owner, enabled) {
        var leftAtMillis = 0L
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP ->
                        if (currentTimeout <= 0) {
                            currentOnLock()
                        } else {
                            leftAtMillis = SystemClock.elapsedRealtime()
                        }
                    Lifecycle.Event.ON_START -> {
                        val elapsed = SystemClock.elapsedRealtime() - leftAtMillis
                        if (leftAtMillis != 0L && elapsed >= currentTimeout * MILLIS_PER_SECOND) currentOnLock()
                        leftAtMillis = 0L
                    }
                    else -> Unit
                }
            }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

private const val MILLIS_PER_SECOND = 1_000L

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
