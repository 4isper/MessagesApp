package com.m4isper.messagesapp.presentation.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.presentation.chat.ChatSearchTopBar
import com.m4isper.messagesapp.presentation.conversations.components.ConversationRow
import com.m4isper.messagesapp.presentation.conversations.components.ConversationSearchResults
import com.m4isper.messagesapp.presentation.conversations.components.ConversationsSelectionTopBar
import com.m4isper.messagesapp.ui.components.LocalSwipeActions
import com.m4isper.messagesapp.ui.components.SwipeActions
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ComposeKeyScenariosTest {
    @get:Rule
    val compose = createComposeRule()

    private val conversation =
        ConversationSummary(
            threadId = 7L,
            participants = listOf(Participant(address = "+79990001122", contactId = 1L, displayName = "Анна")),
            snippet = "Свежее сообщение",
            dateMillis = 1_700_000_000_000L,
            unreadCount = 0,
            messageCount = 3,
        )

    private fun setSwipeContent(
        start: SwipeAction,
        end: SwipeAction,
        onDeleteSwipe: () -> Unit,
        onArchive: () -> Unit,
    ) {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalSwipeActions provides SwipeActions(start = start, end = end)) {
                    ConversationRow(
                        conversation = conversation,
                        onClick = {},
                        onDelete = {},
                        onDeleteSwipe = onDeleteSwipe,
                        onToggleArchive = onArchive,
                        modifier = androidx.compose.ui.Modifier,
                    )
                }
            }
        }
    }

    @Test
    fun `swipe left on conversation row runs the end action`() {
        var deleted = false
        var archived = false
        setSwipeContent(
            start = SwipeAction.ARCHIVE,
            end = SwipeAction.DELETE,
            onDeleteSwipe = { deleted = true },
            onArchive = { archived = true },
        )

        compose.onNodeWithTag("conversation_7").performTouchInput { swipeLeft() }
        compose.waitForIdle()

        assertTrue(deleted)
        assertEquals(false, archived)
    }

    @Test
    fun `swipe right on conversation row runs the start action`() {
        var deleted = false
        var archived = false
        setSwipeContent(
            start = SwipeAction.ARCHIVE,
            end = SwipeAction.DELETE,
            onDeleteSwipe = { deleted = true },
            onArchive = { archived = true },
        )

        compose.onNodeWithTag("conversation_7").performTouchInput { swipeRight() }
        compose.waitForIdle()

        assertTrue(archived)
        assertEquals(false, deleted)
    }

    @Test
    fun `selection mode click toggles the row instead of opening chat`() {
        var opened = false
        var toggled = false
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                CompositionLocalProvider(
                    LocalSwipeActions provides SwipeActions(start = SwipeAction.NONE, end = SwipeAction.NONE),
                ) {
                    ConversationRow(
                        conversation = conversation,
                        onClick = { opened = true },
                        onDelete = {},
                        selectionMode = true,
                        selected = false,
                        onToggleSelected = { toggled = true },
                    )
                }
            }
        }

        compose.onNodeWithTag("conversation_7").performClick()
        compose.waitForIdle()

        assertTrue(toggled)
        assertEquals(false, opened)
    }

    @Test
    fun `selection top bar enables batch actions only with selection`() {
        var deleted = false
        var closed = false
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationsSelectionTopBar(
                    selectedCount = 2,
                    onClose = { closed = true },
                    onArchive = {},
                    onMarkRead = {},
                    onDelete = { deleted = true },
                )
            }
        }

        compose.onNodeWithTag("selection_delete").assertIsEnabled().performClick()
        compose.onNodeWithTag("selection_close").performClick()
        compose.waitForIdle()

        assertTrue(deleted)
        assertTrue(closed)
    }

    @Test
    fun `selection top bar triggers folder assignment only with selection`() {
        var assigned = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationsSelectionTopBar(
                    selectedCount = 1,
                    onClose = {},
                    onAssignFolder = { assigned += 1 },
                    onArchive = {},
                    onMarkRead = {},
                    onDelete = {},
                )
            }
        }

        compose.onNodeWithTag("selection_folder").assertIsEnabled().performClick()
        compose.waitForIdle()

        assertEquals(1, assigned)
    }

    @Test
    fun `selection top bar disables batch actions when nothing is selected`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationsSelectionTopBar(
                    selectedCount = 0,
                    onClose = {},
                    onArchive = {},
                    onMarkRead = {},
                    onDelete = {},
                )
            }
        }

        compose.onNodeWithTag("selection_delete").assertIsNotEnabled()
        compose.onNodeWithTag("selection_folder").assertIsNotEnabled()
    }

    @Test
    fun `search results show highlighted hit and open it on click`() {
        val hit =
            SearchMessageHit(
                threadId = 7L,
                messageKey = "sms-42",
                address = "+79990001122",
                body = "Ваш код 1234",
                timestampMillis = 1_700_000_000_000L,
            )
        var opened: SearchMessageHit? = null
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationSearchResults(
                    conversations = listOf(conversation),
                    hits = listOf(hit),
                    query = "код",
                    onOpenChat = {},
                    onOpenHit = { selected, _ -> opened = selected },
                    onDeleteRequest = {},
                    onSwipeDeleteRequest = {},
                    onArchiveRequest = {},
                    onBlockRequest = {},
                    onMarkReadRequest = {},
                    onMarkUnreadRequest = {},
                    onTogglePin = {},
                    onToggleMute = {},
                )
            }
        }

        compose.onNodeWithTag("search_hit_sms-42").assertIsDisplayed().performClick()
        compose.onNodeWithText("Ваш код 1234", substring = true).assertIsDisplayed()
        compose.waitForIdle()

        assertEquals("sms-42", opened?.messageKey)
    }

    @Test
    fun `chat search top bar shows counter and navigates matches`() {
        var next = 0
        var prev = 0
        var closed = false
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatSearchTopBar(
                    query = "код",
                    onQueryChange = {},
                    matchesCount = 3,
                    currentIndex = 2,
                    onPrev = { prev += 1 },
                    onNext = { next += 1 },
                    onClose = { closed = true },
                )
            }
        }

        compose.onNodeWithText("2/3").assertIsDisplayed()
        compose.onNodeWithTag("chat_search_next").performClick()
        compose.onNodeWithTag("chat_search_prev").performClick()
        compose.onNodeWithTag("chat_search_close").performClick()
        compose.waitForIdle()

        assertEquals(1, next)
        assertEquals(1, prev)
        assertTrue(closed)
    }

    @Test
    fun `chat search top bar propagates typed text to the query owner`() {
        var query by mutableStateOf("")
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatSearchTopBar(
                    query = query,
                    onQueryChange = { query = it },
                    matchesCount = 0,
                    currentIndex = 0,
                    onPrev = {},
                    onNext = {},
                    onClose = {},
                )
            }
        }

        compose.onNodeWithTag("chat_search_input").performTextInput("код")
        compose.waitForIdle()

        assertEquals("код", query)
    }

    @Test
    fun `chat search top bar focuses its input as soon as it appears`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatSearchTopBar(
                    query = "",
                    onQueryChange = {},
                    matchesCount = 0,
                    currentIndex = 0,
                    onPrev = {},
                    onNext = {},
                    onClose = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("chat_search_input").assertIsFocused()
    }

    @Test
    fun `selection overflow menu triggers pin mute and clear folder actions`() {
        var pinned = 0
        var muted = 0
        var cleared = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationsSelectionTopBar(
                    selectedCount = 2,
                    onClose = {},
                    onArchive = {},
                    onMarkRead = {},
                    onDelete = {},
                    onPin = { pinned += 1 },
                    onMute = { muted += 1 },
                    onClearFolder = { cleared += 1 },
                )
            }
        }

        compose.onNodeWithTag("selection_more").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("selection_pin").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("selection_more").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("selection_mute").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("selection_more").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("selection_clear_folder").performClick()
        compose.waitForIdle()

        assertEquals(1, pinned)
        assertEquals(1, muted)
        assertEquals(1, cleared)
    }
}
