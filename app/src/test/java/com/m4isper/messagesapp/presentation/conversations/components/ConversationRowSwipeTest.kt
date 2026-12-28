package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Свайп-действие убирает строку из списка, но её saveable-состояние остаётся в
 * LazyColumn по ключу диалога. Восстановленная «Отменить» строка не должна
 * возвращаться в уже сдвинутом (dismissed) состоянии и повторно срабатывать.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class ConversationRowSwipeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun summary(threadId: Long) =
        ConversationSummary(
            threadId = threadId,
            participants = listOf(Participant(address = "+7999000$threadId", displayName = "Чат $threadId")),
            snippet = "Сообщение $threadId",
            dateMillis = threadId * 1000L,
            unreadCount = 0,
            messageCount = 1,
        )

    private class Harness {
        var conversations by mutableStateOf<List<ConversationSummary>>(emptyList())
        var reveal by mutableStateOf<Set<Long>>(emptySet())
        val swipes = mutableListOf<String>()
    }

    private fun setList(initial: List<ConversationSummary>): Harness {
        val harness = Harness()
        harness.conversations = initial
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationList(
                    conversations = harness.conversations,
                    onOpenChat = {},
                    onDeleteRequest = {},
                    onSwipeDeleteRequest = { conversation ->
                        harness.swipes += "delete:${conversation.threadId}"
                        harness.conversations =
                            harness.conversations.filterNot { item -> item.threadId == conversation.threadId }
                    },
                    onToggleArchive = { conversation ->
                        harness.swipes += "archive:${conversation.threadId}"
                        harness.conversations =
                            harness.conversations.filterNot { item -> item.threadId == conversation.threadId }
                    },
                    revealThreadIds = harness.reveal,
                    onRevealHandled = { harness.reveal = emptySet() },
                )
            }
        }
        return harness
    }

    @Test
    fun `restored chat after swipe delete is not dismissed again`() {
        val full = (1L..6L).map(::summary)
        val harness = setList(full)

        compose.onNodeWithTag("conversation_1").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf("delete:1"), harness.swipes)
        compose.onNodeWithTag("conversation_1").assertDoesNotExist()

        // «Отменить»: строка вернулась в список.
        harness.conversations = full
        harness.reveal = setOf(1L)
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_1").assertIsDisplayed()
        assertEquals(listOf("delete:1"), harness.swipes)
    }

    @Test
    fun `restored chat after swipe archive is not archived again`() {
        val full = (1L..6L).map(::summary)
        val harness = setList(full)

        compose.onNodeWithTag("conversation_1").performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertEquals(listOf("archive:1"), harness.swipes)
        compose.onNodeWithTag("conversation_1").assertDoesNotExist()

        harness.conversations = full
        harness.reveal = setOf(1L)
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_1").assertIsDisplayed()
        assertEquals(listOf("archive:1"), harness.swipes)
    }
}
