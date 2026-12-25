package com.m4isper.messagesapp.presentation.security

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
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

    @Test
    fun `pin input keeps only four digits and unlocks with the right pin`() {
        var unlocked = false
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AppLockScreen(
                    pinHash = hashPin("1234"),
                    onUnlocked = { unlocked = true },
                )
            }
        }

        compose.onNodeWithTag("app_lock_unlock").assertIsNotEnabled()
        compose.onNodeWithTag("app_lock_pin").performTextInput("12ab34")
        compose.waitForIdle()
        compose.onNodeWithTag("app_lock_unlock").assertIsEnabled().performClick()
        compose.waitForIdle()

        assertTrue(unlocked)
    }
}
