package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
@Config(sdk = [34])
class MessageBubbleSelectionSemanticsTest {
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
    fun `selected bubble in batch mode is announced as selected and toggles on click`() {
        var toggled = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageBubble(
                    message = message,
                    onRetry = {},
                    onCopy = {},
                    onDelete = {},
                    batchSelectionMode = true,
                    batchSelected = true,
                    onToggleBatchSelect = { toggled++ },
                )
            }
        }

        compose.onNodeWithText("Привет").assertIsSelected().performClick()
        assertEquals(1, toggled)
    }

    @Test
    fun `unselected bubble in batch mode is not announced as selected`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageBubble(
                    message = message,
                    onRetry = {},
                    onCopy = {},
                    onDelete = {},
                    batchSelectionMode = true,
                    batchSelected = false,
                )
            }
        }

        compose.onNodeWithText("Привет").assertIsNotSelected()
    }

    @Test
    fun `bubble outside batch mode does not expose a selected state`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MessageBubble(
                    message = message,
                    onRetry = {},
                    onCopy = {},
                    onDelete = {},
                )
            }
        }

        compose
            .onNodeWithText("Привет")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }
}
