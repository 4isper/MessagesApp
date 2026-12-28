package com.m4isper.messagesapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.key.KeyEvent
import android.view.KeyEvent as AndroidKeyEvent

/**
 * Реестр обработчиков горячих клавиш активити. Активити отдаёт сюда аппаратные
 * события до фокуса Compose, поэтому сочетания работают и без фокуса на экране:
 * после разблокировки, закрытия диалога или возврата из другой активити.
 */
class KeyShortcutDispatcher {
    private class Handler(
        val priority: Int,
        val isFocused: () -> Boolean,
        val onKeyEvent: (KeyEvent) -> Boolean,
    )

    private val handlers = mutableListOf<Handler>()

    /**
     * Регистрирует обработчик и возвращает функцию снятия регистрации.
     * [priority] больше — выше приоритет, когда фокус не на одном из экранов.
     */
    fun register(
        priority: Int,
        isFocused: () -> Boolean,
        onKeyEvent: (KeyEvent) -> Boolean,
    ): () -> Unit {
        val handler = Handler(priority, isFocused, onKeyEvent)
        handlers += handler
        return { handlers.remove(handler) }
    }

    /**
     * Отдаёт нажатие обработчикам экранов в фокусе, а если таких нет — всем по
     * убыванию приоритета. Отпускание не перехватываем: поле ввода получит пару само.
     */
    fun dispatch(event: AndroidKeyEvent): Boolean {
        if (event.action != AndroidKeyEvent.ACTION_DOWN) return false
        val focused = handlers.filter { handler -> handler.isFocused() }
        val candidates = if (focused.isNotEmpty()) focused else handlers.sortedByDescending { it.priority }
        return candidates.any { handler -> handler.onKeyEvent(KeyEvent(event)) }
    }
}

/** Реестр горячих клавиш текущей активити; null в превью и тестах без провайдера. */
val LocalKeyShortcutDispatcher = staticCompositionLocalOf<KeyShortcutDispatcher?> { null }

/** Регистрирует обработчик горячих клавиш экрана, пока экран в композиции. */
@Composable
fun ScreenKeyShortcuts(
    priority: Int,
    isFocused: () -> Boolean,
    onKeyEvent: (KeyEvent) -> Boolean,
) {
    val dispatcher = LocalKeyShortcutDispatcher.current ?: return
    val latestFocused = rememberUpdatedState(isFocused)
    val latestOnKeyEvent = rememberUpdatedState(onKeyEvent)
    DisposableEffect(dispatcher, priority) {
        val unregister =
            dispatcher.register(
                priority = priority,
                isFocused = { latestFocused.value() },
                onKeyEvent = { event -> latestOnKeyEvent.value(event) },
            )
        onDispose { unregister() }
    }
}
