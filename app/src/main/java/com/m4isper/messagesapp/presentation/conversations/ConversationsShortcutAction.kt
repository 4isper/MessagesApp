package com.m4isper.messagesapp.presentation.conversations

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import com.m4isper.messagesapp.ui.components.isCtrlShortcut
import com.m4isper.messagesapp.ui.components.isEscapeKey

/** Приоритет списка диалогов ниже чата: без фокуса на широком экране клавиши получает открытый чат. */
internal const val CONVERSATIONS_SHORTCUT_PRIORITY = 1

/** Действия горячих клавиш списка диалогов для внешней клавиатуры (планшеты, DeX). */
internal enum class ConversationsShortcutAction {
    OPEN_SEARCH,
    NEW_MESSAGE,
    CLOSE_SEARCH,
    CLEAR_SELECTION,
}

/**
 * Переводит событие клавиатуры в действие списка диалогов: Ctrl/⌘+F — поиск,
 * Ctrl/⌘+N — новое сообщение, Esc — закрыть поиск или снять выделение.
 * Для остальных клавиш возвращает null, чтобы событие шло дальше по цепочке.
 */
internal fun conversationsShortcutAction(
    event: KeyEvent,
    searchMode: Boolean,
    selectionMode: Boolean,
): ConversationsShortcutAction? =
    when {
        event.isCtrlShortcut(Key.F) -> ConversationsShortcutAction.OPEN_SEARCH
        event.isCtrlShortcut(Key.N) -> ConversationsShortcutAction.NEW_MESSAGE
        event.isEscapeKey() && searchMode -> ConversationsShortcutAction.CLOSE_SEARCH
        event.isEscapeKey() && selectionMode -> ConversationsShortcutAction.CLEAR_SELECTION
        else -> null
    }
