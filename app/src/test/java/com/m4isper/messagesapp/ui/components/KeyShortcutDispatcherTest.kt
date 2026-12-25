package com.m4isper.messagesapp.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.view.KeyEvent as AndroidKeyEvent

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyShortcutDispatcherTest {
    @get:Rule
    val compose = createComposeRule()

    private fun keyDown(keyCode: Int): AndroidKeyEvent =
        AndroidKeyEvent(0L, 0L, AndroidKeyEvent.ACTION_DOWN, keyCode, 0)

    @Test
    fun `focused handler wins over higher priority unfocused one`() {
        val dispatcher = KeyShortcutDispatcher()
        val calls = mutableListOf<String>()
        dispatcher.register(priority = 2, isFocused = { false }) {
            calls += "high"
            true
        }
        dispatcher.register(priority = 1, isFocused = { true }) {
            calls += "focused"
            true
        }

        assertTrue(dispatcher.dispatch(keyDown(AndroidKeyEvent.KEYCODE_F)))

        assertEquals(listOf("focused"), calls)
    }

    @Test
    fun `without focus handlers run by descending priority until one consumes`() {
        val dispatcher = KeyShortcutDispatcher()
        val calls = mutableListOf<String>()
        dispatcher.register(priority = 1, isFocused = { false }) {
            calls += "low"
            true
        }
        dispatcher.register(priority = 2, isFocused = { false }) {
            calls += "high"
            false
        }

        assertTrue(dispatcher.dispatch(keyDown(AndroidKeyEvent.KEYCODE_ESCAPE)))

        assertEquals(listOf("high", "low"), calls)
    }

    @Test
    fun `unhandled key releases and unregistered handlers fall through`() {
        val dispatcher = KeyShortcutDispatcher()
        var called = false
        val unregister =
            dispatcher.register(priority = 1, isFocused = { true }) {
                called = true
                true
            }

        assertFalse(dispatcher.dispatch(AndroidKeyEvent(0L, 0L, AndroidKeyEvent.ACTION_UP, 66, 0)))
        unregister()
        assertFalse(dispatcher.dispatch(keyDown(AndroidKeyEvent.KEYCODE_ENTER)))
        assertFalse(called)
    }

    @Test
    fun `screen shortcuts register while composed and unregister when removed`() {
        val dispatcher = KeyShortcutDispatcher()
        var visible by mutableStateOf(true)
        var calls = 0
        compose.setContent {
            CompositionLocalProvider(LocalKeyShortcutDispatcher provides dispatcher) {
                if (visible) {
                    ScreenKeyShortcuts(
                        priority = 1,
                        isFocused = { true },
                        onKeyEvent = { event: KeyEvent ->
                            calls += 1
                            event.key == Key.Enter
                        },
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.runOnIdle {
            assertTrue(dispatcher.dispatch(keyDown(AndroidKeyEvent.KEYCODE_ENTER)))
            assertFalse(dispatcher.dispatch(keyDown(AndroidKeyEvent.KEYCODE_F)))
            visible = false
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertFalse(dispatcher.dispatch(keyDown(AndroidKeyEvent.KEYCODE_ENTER)))
        }
        assertEquals(2, calls)
    }
}
