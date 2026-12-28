package com.m4isper.messagesapp.presentation.media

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MediaViewModelTest {
    private class FakeMediaRepository : MediaRepository {
        var items: List<MediaItem> = emptyList()
        var fail = false

        override suspend fun loadMedia(): List<MediaItem> {
            if (fail) throw SecurityException("denied")
            return items
        }
    }

    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()
    private val media = FakeMediaRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): MediaViewModel =
        MediaViewModel(
            loadMedia = LoadMediaUseCase(media),
            observeConversations = ObserveConversationListUseCase(conversations, archive, block, flags, spam),
        )

    private fun TestScope.collectState(viewModel: MediaViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
    }

    private fun conversation(
        threadId: Long,
        title: String,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000$threadId", displayName = title)),
        snippet = "Привет",
        dateMillis = 100L,
        unreadCount = 0,
        messageCount = 1,
    )

    @Test
    fun `media items load with chat titles in repository order`() =
        runTest {
            conversations.conversations.value = listOf(conversation(7L, "Анна"), conversation(8L, "Борис"))
            media.items =
                listOf(
                    MediaItem(1L, 10L, 7L, "image/jpeg", "photo.jpg", 300L),
                    MediaItem(2L, 11L, 8L, "application/pdf", "doc.pdf", 200L),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.loading)
            assertEquals(listOf("Анна", "Борис"), state.items.map { it.chatTitle })
            assertEquals(listOf(1L, 2L), state.items.map { it.item.partId })
        }

    @Test
    fun `filter period and query selection is kept in state and provider errors leave an empty list`() =
        runTest {
            media.fail = true
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.loading)
            assertEquals(emptyList<MediaEntry>(), viewModel.uiState.value.items)
            assertEquals(MediaPeriod.ALL, viewModel.uiState.value.period)
            assertEquals("", viewModel.uiState.value.query)

            viewModel.setFilter(MediaFilter.AUDIO)
            viewModel.setPeriod(MediaPeriod.MONTH)
            viewModel.setQuery("voice")
            advanceUntilIdle()
            assertEquals(MediaFilter.AUDIO, viewModel.uiState.value.filter)
            assertEquals(MediaPeriod.MONTH, viewModel.uiState.value.period)
            assertEquals("voice", viewModel.uiState.value.query)
        }
}
