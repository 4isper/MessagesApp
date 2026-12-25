package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConversationRowSelectionSemanticsTest {
    @get:Rule
    val compose = createComposeRule()

    private val conversation =
        ConversationSummary(
            threadId = 7,
            participants = listOf(Participant(address = "+79990001122")),
            snippet = "Привет",
            dateMillis = 1_700_000_000_000L,
            unreadCount = 0,
            messageCount = 3,
        )

    @Test
    fun `selected conversation in selection mode is announced as selected and toggles on click`() {
        var toggled = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationRow(
                    conversation = conversation,
                    isArchived = false,
                    onClick = {},
                    onDelete = {},
                    onToggleArchive = null,
                    onBlock = null,
                    onMarkRead = null,
                    onMarkUnread = null,
                    onTogglePin = null,
                    onToggleMute = null,
                    selectionMode = true,
                    selected = true,
                    onToggleSelected = { toggled++ },
                )
            }
        }

        compose.onNodeWithText("Привет").assertIsSelected().performClick()
        assertEquals(1, toggled)
    }

    @Test
    fun `unselected conversation in selection mode is not announced as selected`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationRow(
                    conversation = conversation,
                    isArchived = false,
                    onClick = {},
                    onDelete = {},
                    onToggleArchive = null,
                    onBlock = null,
                    onMarkRead = null,
                    onMarkUnread = null,
                    onTogglePin = null,
                    onToggleMute = null,
                    selectionMode = true,
                    selected = false,
                    onToggleSelected = {},
                )
            }
        }

        compose.onNodeWithText("Привет").assertIsNotSelected()
    }
}
