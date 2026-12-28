package com.m4isper.messagesapp.presentation.security

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppLockScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun tapPin(pin: String) {
        pin.forEach { digit ->
            compose.onNodeWithTag("app_lock_key_$digit").performClick()
        }
        compose.waitForIdle()
    }

    @Test
    fun `right pin on the pad unlocks as soon as the fourth digit is entered`() {
        var unlocked = false
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AppLockScreen(
                    pinHash = hashPin("1234"),
                    onUnlocked = { unlocked = true },
                    attempts = AppLockAttempts(),
                )
            }
        }

        tapPin("1234")

        assertTrue(unlocked)
    }

    @Test
    fun `wrong pin clears the dots and shows an error`() {
        var unlocked = false
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AppLockScreen(
                    pinHash = hashPin("1234"),
                    onUnlocked = { unlocked = true },
                    attempts = AppLockAttempts(),
                )
            }
        }

        tapPin("1111")

        assertFalse(unlocked)
        compose.onNodeWithTag("app_lock_error").assertExists()
        compose
            .onNodeWithTag("app_lock_dots")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "0 of 4 digits"))
    }

    @Test
    fun `five wrong attempts lock the pad with a countdown`() {
        var unlocked = false
        // Часы стоят: иначе тестовые часы Compose успеют прокрутить всю паузу вперёд.
        val attempts = AppLockAttempts(clockNanos = { 0L })
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AppLockScreen(
                    pinHash = hashPin("1234"),
                    onUnlocked = { unlocked = true },
                    attempts = attempts,
                )
            }
        }

        repeat(AppLockAttempts.DEFAULT_MAX_ATTEMPTS) { tapPin("1111") }

        assertFalse(unlocked)
        compose.onNodeWithTag("app_lock_attempts").assertExists()
        compose.onNodeWithTag("app_lock_key_1").assertIsNotEnabled()
    }
}
