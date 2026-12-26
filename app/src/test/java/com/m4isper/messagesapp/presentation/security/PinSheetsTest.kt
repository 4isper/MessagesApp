package com.m4isper.messagesapp.presentation.security

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PinSheetsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun tapPin(pin: String) {
        pin.forEach { digit -> compose.onNodeWithTag("app_lock_key_$digit").performClick() }
        compose.waitForIdle()
    }

    @Test
    fun `setup asks for the pin twice and returns the first entry`() {
        var confirmed: String? = null
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                PinSetupSheet(onConfirm = { confirmed = it }, onDismiss = {})
            }
        }

        tapPin("1234")
        compose.onNodeWithTag("app_lock_setup_next").assertExists().performClick()
        compose.waitForIdle()
        tapPin("1234")

        assertEquals("1234", confirmed)
    }

    @Test
    fun `mismatched repeat clears the input and asks again`() {
        var confirmed: String? = null
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                PinSetupSheet(onConfirm = { confirmed = it }, onDismiss = {})
            }
        }

        tapPin("1234")
        compose.onNodeWithTag("app_lock_setup_next").performClick()
        compose.waitForIdle()
        tapPin("1111")

        assertNull(confirmed)
        compose.onNodeWithTag("app_lock_setup_error").assertExists()

        tapPin("1234")
        assertEquals("1234", confirmed)
    }

    @Test
    fun `verify rejects a wrong pin and returns the right one`() {
        var verified: String? = null
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                PinVerifySheet(
                    title = "Enter the current PIN",
                    pinHash = hashPin("1234"),
                    onVerified = { verified = it },
                    onDismiss = {},
                )
            }
        }

        tapPin("0000")
        assertNull(verified)
        compose.onNodeWithTag("app_lock_verify_error").assertExists()

        tapPin("1234")
        assertEquals("1234", verified)
    }
}
