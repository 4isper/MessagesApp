package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.ui.test.advanceEventTime
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
class MessageBubbleOtpMenuTest {
    @get:Rule
    val compose = createComposeRule()

    private val message =
        Message(
            id = 1,
            threadId = 7,
            address = "+79990001122",
            body = "Код подтверждения 4321",
            timestampMillis = 1_700_000_000_000L,
            direction = MessageDirection.INCOMING,
            status = MessageStatus.RECEIVED,
            isRead = true,
        )

    @Test
    fun `message actions copy the otp code from the bubble menu`() {
        var copied: String? = null
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageBubble(
                    message = message,
                    onRetry = {},
                    onCopy = {},
                    onDelete = {},
                    onCopyOtp = { code -> copied = code },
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
        compose.onNodeWithText("Copy code").assertExists()
        compose.onNodeWithTag("message_copy_code_action").assertExists().performClick()

        assertEquals("4321", copied)
    }
}
