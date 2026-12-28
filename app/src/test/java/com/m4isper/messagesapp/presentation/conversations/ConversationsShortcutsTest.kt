package com.m4isper.messagesapp.presentation.conversations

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
class ConversationsShortcutsTest {
    private fun keyEvent(
        keyCode: Int,
        metaState: Int = 0,
        action: Int = AndroidKeyEvent.ACTION_DOWN,
    ): KeyEvent = KeyEvent(AndroidKeyEvent(0L, 0L, action, keyCode, 0, metaState))

    private fun ctrlShortcut(keyCode: Int): KeyEvent = keyEvent(keyCode, AndroidKeyEvent.META_CTRL_ON)

    private fun actionFor(
        event: KeyEvent,
        searchMode: Boolean = false,
        selectionMode: Boolean = false,
    ): ConversationsShortcutAction? =
        conversationsShortcutAction(event = event, searchMode = searchMode, selectionMode = selectionMode)

    @Test
    fun `ctrl f and cmd f open list search`() {
        assertEquals(
            ConversationsShortcutAction.OPEN_SEARCH,
            actionFor(ctrlShortcut(AndroidKeyEvent.KEYCODE_F)),
        )
        assertEquals(
            ConversationsShortcutAction.OPEN_SEARCH,
            actionFor(keyEvent(AndroidKeyEvent.KEYCODE_F, AndroidKeyEvent.META_META_ON), searchMode = true),
        )
    }

    @Test
    fun `ctrl n opens a new message`() {
        assertEquals(
            ConversationsShortcutAction.NEW_MESSAGE,
            actionFor(ctrlShortcut(AndroidKeyEvent.KEYCODE_N)),
        )
        assertEquals(
            ConversationsShortcutAction.NEW_MESSAGE,
            actionFor(ctrlShortcut(AndroidKeyEvent.KEYCODE_N), selectionMode = true),
        )
        assertNull(
            actionFor(
                keyEvent(AndroidKeyEvent.KEYCODE_N, AndroidKeyEvent.META_CTRL_ON or AndroidKeyEvent.META_SHIFT_ON),
            ),
        )
    }

    @Test
    fun `escape closes search first and otherwise clears selection`() {
        val escape = keyEvent(AndroidKeyEvent.KEYCODE_ESCAPE)
        assertEquals(
            ConversationsShortcutAction.CLOSE_SEARCH,
            actionFor(escape, searchMode = true),
        )
        assertEquals(
            ConversationsShortcutAction.CLEAR_SELECTION,
            actionFor(escape, selectionMode = true),
        )
        assertNull(actionFor(escape))
    }

    @Test
    fun `other keys and key releases are not list shortcuts`() {
        assertNull(actionFor(keyEvent(AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.META_CTRL_ON)))
        assertNull(
            actionFor(
                keyEvent(AndroidKeyEvent.KEYCODE_F, AndroidKeyEvent.META_CTRL_ON, AndroidKeyEvent.ACTION_UP),
            ),
        )
        assertNull(actionFor(keyEvent(AndroidKeyEvent.KEYCODE_ESCAPE, AndroidKeyEvent.META_ALT_ON)))
    }
}
