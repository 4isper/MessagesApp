package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MessageComposerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `counter hidden for empty draft`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(draft = "", onDraftChange = {}, onSend = {}, sending = false)
            }
        }
        compose.onNodeWithTag("chat_sms_counter").assertDoesNotExist()
    }

    @Test
    fun `counter shows gsm7 part and remaining characters`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(draft = "Hello", onDraftChange = {}, onSend = {}, sending = false)
            }
        }
        compose.onNodeWithTag("chat_sms_counter").assertIsDisplayed()
        compose
            .onNodeWithContentDescription("Message part 1, 155 characters remaining")
            .assertIsDisplayed()
    }

    @Test
    fun `typing updates counter and switches to unicode`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                var draft by remember { mutableStateOf("") }
                MessageComposer(draft = draft, onDraftChange = { draft = it }, onSend = {}, sending = false)
            }
        }
        compose.onNodeWithTag("chat_input").performTextInput("Привет")
        compose.waitForIdle()
        compose
            .onNodeWithContentDescription("Message part 1, 64 characters remaining")
            .assertIsDisplayed()
    }

    @Test
    fun `multipart counter shows second part and remainder`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(draft = "a".repeat(161), onDraftChange = {}, onSend = {}, sending = false)
            }
        }
        compose
            .onNodeWithContentDescription("Message part 2, 145 characters remaining")
            .assertIsDisplayed()
    }

    @Test
    fun `composer row has only add and send actions`() {
        var addClicks = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(
                    draft = "",
                    onDraftChange = {},
                    onSend = {},
                    sending = false,
                    onAddClick = { addClicks += 1 },
                )
            }
        }
        compose.onNodeWithTag("chat_add").assertIsDisplayed().performClick()
        compose.onNodeWithTag("chat_send").assertIsDisplayed()
        compose.onNodeWithTag("chat_attach").assertDoesNotExist()
        compose.onNodeWithTag("chat_schedule").assertDoesNotExist()
        compose.onNodeWithTag("chat_templates").assertDoesNotExist()
        assertEquals(1, addClicks)
    }

    @Test
    fun `sim badge appears with label and clicks through`() {
        var simClicks = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(
                    draft = "",
                    onDraftChange = {},
                    onSend = {},
                    sending = false,
                    simBadgeLabel = "Рабочая",
                    onSimBadgeClick = { simClicks += 1 },
                )
            }
        }
        compose.onNodeWithTag("sim_selector").assertIsDisplayed().performClick()
        assertEquals(1, simClicks)
    }

    @Test
    fun `sim badge hidden without label`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(
                    draft = "",
                    onDraftChange = {},
                    onSend = {},
                    sending = false,
                    onSimBadgeClick = {},
                )
            }
        }
        compose.onNodeWithTag("sim_selector").assertDoesNotExist()
    }

    @Test
    fun `subject switches counter to mms payload`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(
                    draft = "Hello",
                    onDraftChange = {},
                    onSend = {},
                    sending = false,
                    subject = "Trip",
                )
            }
        }
        compose.onNodeWithTag("chat_sms_counter").assertIsDisplayed().assertTextContains("MMS", substring = true)
    }

    @Test
    fun `tray slot is rendered when provided`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(
                    draft = "",
                    onDraftChange = {},
                    onSend = {},
                    sending = false,
                    tray = { Text("tray-probe", modifier = Modifier.testTag("tray_probe")) },
                )
            }
        }
        compose.onNodeWithTag("tray_probe").assertIsDisplayed()
    }

    @Test
    fun `tray slot is absent by default`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(draft = "", onDraftChange = {}, onSend = {}, sending = false)
            }
        }
        compose.onNodeWithTag("tray_probe").assertDoesNotExist()
    }

    @Test
    fun `empty composer shows mic and hides send when recording callback provided`() {
        var micClicks = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(
                    draft = "",
                    onDraftChange = {},
                    onSend = {},
                    sending = false,
                    onMicClick = { micClicks += 1 },
                )
            }
        }
        compose.onNodeWithTag("chat_mic").assertIsDisplayed().performClick()
        compose.onNodeWithTag("chat_send").assertDoesNotExist()
        assertEquals(1, micClicks)
    }

    @Test
    fun `typing swaps mic for send`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(
                    draft = "Hi",
                    onDraftChange = {},
                    onSend = {},
                    sending = false,
                    onMicClick = {},
                )
            }
        }
        compose.onNodeWithTag("chat_mic").assertDoesNotExist()
        compose.onNodeWithTag("chat_send").assertIsDisplayed()
    }

    @Test
    fun `sending shows progress inside send button`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageComposer(
                    draft = "Hi",
                    onDraftChange = {},
                    onSend = {},
                    sending = true,
                )
            }
        }
        compose.onNodeWithTag("chat_send_progress").assertIsDisplayed()
        compose.onNodeWithTag("chat_send").assertIsDisplayed()
    }
}
