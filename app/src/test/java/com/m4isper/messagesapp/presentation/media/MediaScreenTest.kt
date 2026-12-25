package com.m4isper.messagesapp.presentation.media

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.MediaItem
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.repository.MediaRepository
import com.m4isper.messagesapp.domain.usecase.LoadMediaUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSpamStore
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private class FakeMediaRepository : MediaRepository {
        var items: List<MediaItem> = emptyList()

        override suspend fun loadMedia(): List<MediaItem> = items
    }

    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()
    private val media = FakeMediaRepository()

    private fun setScreen() {
        val viewModel =
            MediaViewModel(
                loadMedia = LoadMediaUseCase(media),
                observeConversations = ObserveConversationListUseCase(conversations, archive, block, flags, spam),
            )
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MediaScreen(onBack = {}, showBackButton = true, viewModel = viewModel)
            }
        }
    }

    private fun seed() {
        conversations.conversations.value =
            listOf(
                ConversationSummary(
                    threadId = 7L,
                    participants = listOf(Participant(address = "+79990007", displayName = "Анна")),
                    snippet = "Привет",
                    dateMillis = 100L,
                    unreadCount = 0,
                    messageCount = 1,
                ),
            )
        media.items =
            listOf(
                MediaItem(1L, 10L, 7L, "image/jpeg", "photo.jpg", 300L),
                MediaItem(2L, 11L, 7L, "image/png", "screen.png", 200L),
                MediaItem(3L, 12L, 7L, "application/pdf", "doc.pdf", 100L),
            )
    }

    @Test
    fun `all filter shows the list with items`() {
        seed()
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("media_list").assertExists()
        compose.onNodeWithTag("media_item_1").assertExists()
        compose.onNodeWithTag("media_item_3").assertExists()
        compose.onNodeWithTag("media_grid").assertDoesNotExist()
    }

    @Test
    fun `photos filter shows the grid and multi-select toggles tiles`() {
        seed()
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("media_filter_images").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("media_grid").assertExists()
        compose.onNodeWithTag("media_tile_1").assertExists()
        compose.onNodeWithTag("media_tile_2").assertExists()
        compose.onNodeWithTag("media_tile_3").assertDoesNotExist()
        compose.onNodeWithTag("media_selection_top_bar").assertDoesNotExist()

        compose.onNodeWithTag("media_tile_1").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithTag("media_selection_top_bar").assertExists()
        compose.onNodeWithText("1 selected").assertExists()

        compose.onNodeWithTag("media_tile_2").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2 selected").assertExists()

        compose.onNodeWithTag("media_tile_1").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("1 selected").assertExists()

        compose.onNodeWithTag("media_selection_close").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("media_selection_top_bar").assertDoesNotExist()
        compose.onNodeWithTag("media_grid").assertExists()
    }

    @Test
    fun `empty filter result offers reset back to all items`() {
        seed()
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("media_filter_audio").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("No attachments in this category").assertExists()

        compose.onNodeWithText("Show all").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("media_list").assertExists()
        compose.onNodeWithTag("media_item_1").assertExists()
    }
}
