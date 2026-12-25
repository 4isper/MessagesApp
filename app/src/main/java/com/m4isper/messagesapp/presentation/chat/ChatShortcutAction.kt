package com.m4isper.messagesapp.presentation.chat

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import com.m4isper.messagesapp.ui.components.isCtrlShortcut
import com.m4isper.messagesapp.ui.components.isEscapeKey

/** Приоритет чата выше списка: на широком экране без фокуса клавиши адресуются открытому чату. */
internal const val CHAT_SHORTCUT_PRIORITY = 2

/** Действия горячих клавиш открытого чата для внешней клавиатуры (планшеты, DeX). */
internal enum class ChatShortcutAction {
    SEND,
    OPEN_SEARCH,
    CLOSE_SEARCH,
    CLEAR_SELECTION,
    EXIT_TEXT_SELECTION,
    BACK,
}

/**
 * Переводит событие клавиатуры в действие чата: Ctrl/⌘+Enter — отправить черновик,
 * Ctrl/⌘+F — поиск по переписке, Esc — закрыть поиск, снять выделение сообщений
 * или выйти из чата. Готовность черновика к отправке проверяет вызывающий экран.
 */
internal fun chatShortcutAction(
    event: KeyEvent,
    searchOpen: Boolean,
    selectionMode: Boolean,
    textSelectionActive: Boolean,
): ChatShortcutAction? =
    when {
        event.isCtrlShortcut(Key.F) -> ChatShortcutAction.OPEN_SEARCH
        event.isCtrlShortcut(Key.Enter) && !searchOpen -> ChatShortcutAction.SEND
        !event.isEscapeKey() -> null
        searchOpen -> ChatShortcutAction.CLOSE_SEARCH
        selectionMode -> ChatShortcutAction.CLEAR_SELECTION
        textSelectionActive -> ChatShortcutAction.EXIT_TEXT_SELECTION
        else -> ChatShortcutAction.BACK
    }
