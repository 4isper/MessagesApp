package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.ui.test.advanceEventTime
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h1200dp")
class MessageBubblePinTest {
    @get:Rule
    val compose = createComposeRule()

    private val message =
        Message(
            id = 1,
            threadId = 7,
            address = "+79990001122",
            body = "Привет",
            timestampMillis = 1_700_000_000_000L,
            direction = MessageDirection.INCOMING,
            status = MessageStatus.RECEIVED,
            isRead = true,
        )

    @Test
    fun `bubble menu toggles pin`() {
        var pinClicks = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageBubble(
                    message = message,
                    onRetry = {},
                    onCopy = {},
                    onDelete = {},
                    pinned = false,
                    onTogglePinned = { pinClicks += 1 },
                )
            }
        }

        compose
            .onNodeWithTag("bubble_body_sms-1", useUnmergedTree = true)
            .performTouchInput {
                down(center)
                advanceEventTime(1_000)
                up()
            }
        compose.waitForIdle()
        compose.onNodeWithText("Pin message").assertExists()
        compose.onNodeWithTag("message_pin_action").assertExists().performClick()

        assertEquals(1, pinClicks)
    }

    @Test
    fun `pinned bubble shows the pin indicator`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageBubble(
                    message = message,
                    onRetry = {},
                    onCopy = {},
                    onDelete = {},
                    pinned = true,
                )
            }
        }

        compose.onNodeWithContentDescription("Pinned").assertExists()
    }
}
