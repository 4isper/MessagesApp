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
 * Поведение списка при вставке строк выше видимой области: LazyColumn удерживает
 * прежний первый видимый элемент по ключу, поэтому новые и восстановленные отменой
 * диалоги сами по себе остаются за верхней границей экрана.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class ConversationListTest {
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
        var hits by mutableStateOf<List<SearchMessageHit>>(emptyList())
        var reveal by mutableStateOf<Set<Long>>(emptySet())
        var handled = 0
    }

    private fun setList(
        initial: List<ConversationSummary>,
        hits: List<SearchMessageHit> = emptyList(),
    ): Harness {
        val harness = Harness()
        harness.conversations = initial
        harness.hits = hits
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationList(
                    conversations = harness.conversations,
                    onOpenChat = {},
                    onDeleteRequest = {},
                    hits = harness.hits,
                    hitsQuery = "запрос",
                    onOpenHit = {},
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
    fun `restored conversation hidden by the key anchor is revealed`() {
        val full = (1L..12L).map(::summary)
        val harness = setList(full)
        compose.onNodeWithTag("conversation_1").assertIsDisplayed()

        // Строка ушла из списка (архивация или удаление верхнего диалога).
        harness.conversations = full.drop(1)
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_1").assertDoesNotExist()
        compose.onNodeWithTag("conversation_2").assertIsDisplayed()

        // «Отменить» вернуло строку наверх: она должна оказаться на экране, а не над ним.
        harness.conversations = full
        harness.reveal = setOf(1L)
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_1").assertIsDisplayed()
        compose.onNodeWithTag("conversation_2").assertIsDisplayed()
        assertEquals(1, harness.handled)
        assertTrue(harness.reveal.isEmpty())
    }

    @Test
    fun `new conversation at the top is shown when the list is at the top`() {
        val rest = (2L..12L).map(::summary)
        val harness = setList(rest)
        compose.onNodeWithTag("conversation_2").assertIsDisplayed()

        harness.conversations = listOf(summary(1L)) + rest
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_1").assertIsDisplayed()
        compose.onNodeWithTag("conversation_2").assertIsDisplayed()
    }

    @Test
    fun `new conversation at the top does not move a scrolled list`() {
        val rest = (2L..12L).map(::summary)
        val harness = setList(rest)
        compose.onNodeWithTag("conversation_list").performScrollToIndex(10)
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_12").assertIsDisplayed()

        harness.conversations = listOf(summary(1L)) + rest
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_12").assertIsDisplayed()
        compose.onNodeWithTag("conversation_1").assertDoesNotExist()
    }

    @Test
    fun `reveal scrolls to a visible row and consumes the request`() {
        val harness = setList((1L..4L).map(::summary))

        harness.reveal = setOf(2L)
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_2").assertIsDisplayed()
        assertEquals(1, harness.handled)
        assertTrue(harness.reveal.isEmpty())
    }

    @Test
    fun `reveal for a missing row is consumed without scrolling`() {
        val harness = setList((1L..12L).map(::summary))

        harness.reveal = setOf(99L)
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_1").assertIsDisplayed()
        assertEquals(1, harness.handled)
        assertTrue(harness.reveal.isEmpty())
    }

    @Test
    fun `reveal accounts for the search hits section above the chats`() {
        val hits =
            (1..10).map { index -> SearchMessageHit(2L, "sms-$index", "+79990002", "Чат 2", index.toLong()) }
        val full = (1L..12L).map(::summary)
        val harness = setList(full, hits)
        // items: заголовок «Сообщения» (0), 10 совпадений (1..10), первый чат — 11.
        compose.onNodeWithTag("conversation_list").performScrollToIndex(11)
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
    }
}
