package com.m4isper.messagesapp.presentation.starred

import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.usecase.ObserveConversationFlagsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessageStarredUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeStarredStore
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class StarredViewModelTest {
    private val store = FakeStarredStore()
    private val repository = FakeConversationRepository()
    private val flags = FakeFlagsStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): StarredViewModel =
        StarredViewModel(
            observeStarredMessages = ObserveStarredMessagesUseCase(store, repository),
            observeConversationFlags = ObserveConversationFlagsUseCase(flags),
            setMessageStarred = SetMessageStarredUseCase(store),
        )

    private fun TestScope.collectState(viewModel: StarredViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    private fun hit(
        key: String,
        time: Long,
    ): SearchMessageHit =
        SearchMessageHit(
            threadId = 1L,
            messageKey = key,
            address = "+79990001122",
            body = "body $key",
            timestampMillis = time,
        )

    @Test
    fun `empty store shows the empty state`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertEquals(Loadable.Empty, viewModel.uiState.value.content)
        }

    @Test
    fun `starred keys load messages newest first and unstar removes one`() =
        runTest {
            repository.messagesByKeys =
                mapOf(
                    "sms-1" to hit("sms-1", 10L),
                    "mms-2" to hit("mms-2", 20L),
                )
            store.keys.value = setOf("sms-1", "mms-2")
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            val content = viewModel.uiState.value.content as Loadable.Content
            assertEquals(listOf("mms-2", "sms-1"), content.data.map { it.messageKey })

            viewModel.unstar("mms-2")
            advanceUntilIdle()

            val remaining = viewModel.uiState.value.content as Loadable.Content
            assertEquals(listOf("sms-1"), remaining.data.map { it.messageKey })
            assertEquals(setOf("sms-1"), store.keys.value)
        }

    @Test
    fun `load failure shows the error state`() =
        runTest {
            repository.loadError = IllegalStateException("provider is unavailable")
            store.keys.value = setOf("sms-1")
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.content is Loadable.Error)
        }

    @Test
    fun `messages from locked chats are hidden from starred`() =
        runTest {
            repository.messagesByKeys = mapOf("sms-1" to hit("sms-1", 10L))
            store.keys.value = setOf("sms-1")
            flags.state.value = flags.state.value.copy(lockedThreadIds = setOf(1L))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertEquals(Loadable.Empty, viewModel.uiState.value.content)
        }
}
