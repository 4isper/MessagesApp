package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Поиск рисует сообщения и чаты одним LazyColumn: восстановленный «Отменить» чат
 * должен оказаться на экране с учётом секции совпадений над ним.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class ConversationSearchResultsTest {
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

    private fun hits(count: Int): List<SearchMessageHit> =
        (1..count).map { index -> SearchMessageHit(2L, "sms-$index", "+79990002", "Чат 2", index.toLong()) }

    private class Harness {
        var conversations by mutableStateOf<List<ConversationSummary>>(emptyList())
        var hits by mutableStateOf<List<SearchMessageHit>>(emptyList())
        var reveal by mutableStateOf<Set<Long>>(emptySet())
        var handled = 0
    }

    private fun setResults(
        conversations: List<ConversationSummary>,
        hits: List<SearchMessageHit>,
    ): Harness {
        val harness = Harness()
        harness.conversations = conversations
        harness.hits = hits
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationSearchResults(
                    conversations = harness.conversations,
                    hits = harness.hits,
                    query = "Отчёт",
                    onOpenChat = {},
                    onOpenHit = { _, _ -> },
                    onDeleteRequest = {},
                    onSwipeDeleteRequest = {},
                    onArchiveRequest = {},
                    onBlockRequest = {},
                    onMarkReadRequest = {},
                    onMarkUnreadRequest = {},
                    onTogglePin = {},
                    onToggleMute = {},
                    revealThreadIds = harness.reveal,
                    onRevealHandled = {
                        harness.handled += 1
                        harness.reveal = emptySet()
                    },
                )
            }
        }
        return harness
    }

    @Test
    fun `restored chat below the message hits is revealed`() {
        val full = (1L..12L).map(::summary)
        val harness = setResults(full, hits(10))
        // items: заголовок «Сообщения» (0), 10 совпадений (1..10), заголовок «Чаты» (11), чат 1 — 12.
        compose.onNodeWithTag("search_results").performScrollToIndex(12)
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_1").assertIsDisplayed()

        harness.conversations = full.drop(1)
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_1").assertDoesNotExist()

        harness.conversations = full
        harness.reveal = setOf(1L)
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_1").assertIsDisplayed()
        assertEquals(1, harness.handled)
        assertTrue(harness.reveal.isEmpty())
    }

    @Test
    fun `restored chat is revealed when there are no message hits`() {
        val full = (1L..12L).map(::summary)
        val harness = setResults(full, emptyList())
        // items: заголовок «Чаты» (0), чат 1 — 1.
        compose.onNodeWithTag("search_results").performScrollToIndex(6)
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_7").assertIsDisplayed()

        harness.conversations = full.drop(1)
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_1").assertDoesNotExist()

        harness.conversations = full
        harness.reveal = setOf(1L)
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_1").assertIsDisplayed()
        assertEquals(1, harness.handled)
    }

    @Test
    fun `reveal for a chat filtered out of search is consumed without scrolling`() {
        val harness = setResults((1L..4L).map(::summary), emptyList())

        harness.reveal = setOf(99L)
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_1").assertIsDisplayed()
        assertEquals(1, harness.handled)
        assertTrue(harness.reveal.isEmpty())
    }
}
