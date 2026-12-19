package com.m4isper.messagesapp.presentation.security

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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

/** Уход приложения в фон снова запирает его: при возврате спросим PIN. */
@Composable
internal fun LockOnBackground(
    enabled: Boolean,
    onLock: () -> Unit,
) {
    val owner = LocalLifecycleOwner.current
    val currentOnLock by rememberUpdatedState(onLock)
    DisposableEffect(owner, enabled) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP && enabled) currentOnLock()
            }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
