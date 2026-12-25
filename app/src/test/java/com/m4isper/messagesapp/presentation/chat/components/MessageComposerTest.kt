package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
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
}
