package com.m4isper.messagesapp.presentation.chat

import androidx.compose.ui.input.key.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.view.KeyEvent as AndroidKeyEvent

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatShortcutsTest {
    private fun keyEvent(
        keyCode: Int,
        metaState: Int = 0,
        action: Int = AndroidKeyEvent.ACTION_DOWN,
    ): KeyEvent = KeyEvent(AndroidKeyEvent(0L, 0L, action, keyCode, 0, metaState))

    private fun ctrlShortcut(keyCode: Int): KeyEvent = keyEvent(keyCode, AndroidKeyEvent.META_CTRL_ON)

    private fun actionFor(
        event: KeyEvent,
        searchOpen: Boolean = false,
        selectionMode: Boolean = false,
        textSelectionActive: Boolean = false,
    ): ChatShortcutAction? =
        chatShortcutAction(
            event = event,
            searchOpen = searchOpen,
            selectionMode = selectionMode,
            textSelectionActive = textSelectionActive,
        )

    @Test
    fun `ctrl enter sends draft and cmd enter works too`() {
        assertEquals(ChatShortcutAction.SEND, actionFor(ctrlShortcut(AndroidKeyEvent.KEYCODE_ENTER)))
        assertEquals(
            ChatShortcutAction.SEND,
            actionFor(keyEvent(AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.META_META_ON)),
        )
    }

    @Test
    fun `ctrl enter is ignored in search and with other modifiers or key up`() {
        assertNull(actionFor(ctrlShortcut(AndroidKeyEvent.KEYCODE_ENTER), searchOpen = true))
        assertNull(
            actionFor(
                keyEvent(
                    AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.META_CTRL_ON or AndroidKeyEvent.META_SHIFT_ON,
                ),
            ),
        )
        assertNull(
            actionFor(
                keyEvent(
                    AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.META_CTRL_ON or AndroidKeyEvent.META_ALT_ON,
                ),
            ),
        )
        assertNull(
            actionFor(
                keyEvent(
                    AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.META_CTRL_ON,
                    AndroidKeyEvent.ACTION_UP,
                ),
            ),
        )
    }

    @Test
    fun `ctrl f opens chat search even while search or selection is active`() {
        assertEquals(ChatShortcutAction.OPEN_SEARCH, actionFor(ctrlShortcut(AndroidKeyEvent.KEYCODE_F)))
        assertEquals(
            ChatShortcutAction.OPEN_SEARCH,
            actionFor(ctrlShortcut(AndroidKeyEvent.KEYCODE_F), searchOpen = true),
        )
        assertEquals(
            ChatShortcutAction.OPEN_SEARCH,
            actionFor(
                keyEvent(AndroidKeyEvent.KEYCODE_F, AndroidKeyEvent.META_META_ON),
                selectionMode = true,
            ),
        )
        assertNull(
            actionFor(
                keyEvent(AndroidKeyEvent.KEYCODE_F, AndroidKeyEvent.META_CTRL_ON or AndroidKeyEvent.META_SHIFT_ON),
            ),
        )
    }

    @Test
    fun `escape closes search first then selection then text selection then leaves chat`() {
        val escape = keyEvent(AndroidKeyEvent.KEYCODE_ESCAPE)
        assertEquals(
            ChatShortcutAction.CLOSE_SEARCH,
            actionFor(escape, searchOpen = true, selectionMode = true, textSelectionActive = true),
        )
        assertEquals(
            ChatShortcutAction.CLEAR_SELECTION,
            actionFor(escape, selectionMode = true, textSelectionActive = true),
        )
        assertEquals(ChatShortcutAction.EXIT_TEXT_SELECTION, actionFor(escape, textSelectionActive = true))
        assertEquals(ChatShortcutAction.BACK, actionFor(escape))
    }

    @Test
    fun `plain enter and modified escape are not chat shortcuts`() {
        assertNull(actionFor(keyEvent(AndroidKeyEvent.KEYCODE_ENTER)))
        assertNull(actionFor(keyEvent(AndroidKeyEvent.KEYCODE_ESCAPE, AndroidKeyEvent.META_CTRL_ON)))
        assertNull(
            actionFor(
                keyEvent(
                    AndroidKeyEvent.KEYCODE_ESCAPE,
                    0,
                    AndroidKeyEvent.ACTION_UP,
                ),
            ),
        )
    }
}
