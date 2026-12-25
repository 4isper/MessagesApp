package com.m4isper.messagesapp.presentation.archive

import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SearchMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeChatFolderStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSpamStore
import com.m4isper.messagesapp.testing.FakeStarredStore
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ArchiveScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()
    private val drafts = FakeDraftStore()
    private val folders = FakeChatFolderStore()
    private val starred = FakeStarredStore()

    private fun summary(
        threadId: Long,
        title: String,
        snippet: String,
        date: Long,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000$threadId", displayName = title)),
        snippet = snippet,
        dateMillis = date,
        unreadCount = 0,
        messageCount = 1,
    )

    private fun setScreen(onOpenChat: (Long) -> Unit = {}) {
        val viewModel =
            ArchiveViewModel(
                observeConversationList = ObserveConversationListUseCase(conversations, archive, block, flags, spam),
                setConversationArchived = SetConversationArchivedUseCase(archive),
                deleteConversationUseCase = DeleteConversationUseCase(conversations),
                observeDrafts = ObserveDraftsUseCase(drafts),
                observeChatFolders = ObserveChatFoldersUseCase(folders),
                observeStarredMessages = ObserveStarredMessagesUseCase(starred, conversations),
                searchMessages = SearchMessagesUseCase(conversations, starred),
                setChatFolders = SetChatFoldersUseCase(folders),
            )
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ArchiveScreen(
                    onOpenChat = { threadId, _, _, _, _ -> onOpenChat(threadId) },
                    onBack = {},
                    showBackButton = true,
                    viewModel = viewModel,
                )
            }
        }
    }

    @Test
    fun `search filters archived chats and reset brings the full list back`() {
        conversations.conversations.value =
            listOf(
                summary(1L, "Анна", "Привет", 300L),
                summary(2L, "Борис", "Дела", 200L),
            )
        archive.archived.value = setOf(1L, 2L)
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_1").assertExists()
        compose.onNodeWithTag("conversation_2").assertExists()

        compose.onNodeWithTag("archive_search").performTextInput("Борис")
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_1").assertDoesNotExist()
        compose.onNodeWithTag("conversation_2").assertExists()

        compose.onNodeWithTag("archive_search").performTextClearance()
        compose.onNodeWithTag("archive_search").performTextInput("zzz")
        compose.waitForIdle()
        compose.onNodeWithText("Nothing found in the archive").assertExists()

        compose.onNodeWithText("Show all").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_1").assertExists()
        compose.onNodeWithTag("conversation_2").assertExists()
        compose.onNodeWithText("Nothing found in the archive").assertDoesNotExist()
    }

    @Test
    fun `folder chips filter archived chats and an empty folder offers a reset`() {
        conversations.conversations.value =
            listOf(
                summary(1L, "Анна", "Привет", 300L),
                summary(2L, "Борис", "Дела", 200L),
            )
        archive.archived.value = setOf(1L, 2L)
        folders.state.value =
            ChatFolders(
                folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа"), ChatFolder("f3", "Пусто")),
                assignments = mapOf(1L to "f1", 2L to "f2"),
            )
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("conversation_folder_f2").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_2").assertExists()
        compose.onNodeWithTag("conversation_1").assertDoesNotExist()

        compose.onNodeWithTag("conversation_folder_f2").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_1").assertExists()

        compose.onNodeWithTag("conversation_folder_f3").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("No conversations match this filter").assertExists()

        compose.onNodeWithText("Show all").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_1").assertExists()
        compose.onNodeWithTag("conversation_2").assertExists()
    }

    @Test
    fun `message search hits appear after debounce and open the chat`() {
        conversations.conversations.value = listOf(summary(1L, "Анна", "Привет", 300L))
        archive.archived.value = setOf(1L)
        conversations.searchResult =
            listOf(SearchMessageHit(1L, "sms-20", "+79990001", "Секретный код", 250L))
        var openedThread: Long? = null
        setScreen(onOpenChat = { threadId -> openedThread = threadId })
        compose.waitForIdle()

        compose.onNodeWithTag("archive_search").performTextInput("код")
        compose.waitForIdle()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        compose.waitForIdle()

        compose.onNodeWithTag("search_hit_sms-20").assertExists().performClick()
        compose.waitForIdle()
        assertEquals(1L, openedThread)
    }

    @Test
    fun `selection mode batch unarchives and assigns folders from the archive`() {
        conversations.conversations.value =
            listOf(
                summary(1L, "Анна", "Привет", 300L),
                summary(2L, "Борис", "Дела", 200L),
            )
        archive.archived.value = setOf(1L, 2L)
        folders.state.value = ChatFolders(folders = listOf(ChatFolder("f1", "Семья")))
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("archive_select").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("archive_selection_top_bar").assertExists()

        compose.onNodeWithTag("conversation_1").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("archive_selection_unarchive").performClick()
        compose.waitForIdle()
        assertFalse(1L in archive.archived.value)
        compose.onNodeWithTag("archive_selection_top_bar").assertDoesNotExist()

        compose.onNodeWithTag("archive_select").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("conversation_2").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("archive_selection_folder").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("folder_assign_f1").performClick()
        compose.waitForIdle()
        assertEquals("f1", folders.state.value.assignments[2L])
        compose.onNodeWithTag("archive_selection_top_bar").assertDoesNotExist()
    }
}
