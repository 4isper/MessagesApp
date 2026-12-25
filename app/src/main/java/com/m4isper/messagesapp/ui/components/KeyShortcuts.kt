package com.m4isper.messagesapp.ui.components

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * Нажатие Ctrl (внешняя клавиатура Android, планшеты, DeX) или ⌘ (Meta) вместе с [key].
 * Shift и Alt исключают сочетание, а KeyUp не перехватываем: иначе поле ввода
 * потеряет парное событие отпускания.
 */
internal fun KeyEvent.isCtrlShortcut(key: Key): Boolean =
    type == KeyEventType.KeyDown &&
        this.key == key &&
        (isCtrlPressed || isMetaPressed) &&
        !isShiftPressed &&
        !isAltPressed

/** Esc без модификаторов — «закрыть режим / назад» на внешней клавиатуре. */
internal fun KeyEvent.isEscapeKey(): Boolean =
    type == KeyEventType.KeyDown &&
        key == Key.Escape &&
        !isCtrlPressed &&
        !isMetaPressed &&
        !isShiftPressed &&
        !isAltPressed
