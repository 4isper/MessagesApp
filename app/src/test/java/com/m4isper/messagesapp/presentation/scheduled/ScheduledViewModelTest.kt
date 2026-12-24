package com.m4isper.messagesapp.presentation.scheduled

import android.app.AlarmManager
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.UpdateScheduledMessageUseCase
import com.m4isper.messagesapp.presentation.chat.ScheduledSendAlarmScheduler
import com.m4isper.messagesapp.presentation.chat.ScheduledSendReceiver
import com.m4isper.messagesapp.testing.FakeSimRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScheduledViewModelTest {
    private val context = RuntimeEnvironment.getApplication()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val store =
        object : ScheduledMessageStore {
            val messages = MutableStateFlow<List<ScheduledMessage>>(emptyList())

            override fun observeScheduledMessages(): Flow<List<ScheduledMessage>> = messages

            override suspend fun add(message: ScheduledMessage) {
                messages.value = messages.value.filterNot { it.id == message.id } + message
            }

            override suspend fun remove(id: String) {
                messages.value = messages.value.filterNot { it.id == id }
            }
        }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ScheduledViewModel =
        ScheduledViewModel(
            observeScheduled = ObserveScheduledMessagesUseCase(store),
            cancelScheduled = CancelScheduledMessageUseCase(store),
            updateScheduled = UpdateScheduledMessageUseCase(store),
            alarmScheduler = ScheduledSendAlarmScheduler(context),
            loadSims = LoadSimsUseCase(FakeSimRepository()),
        )

    private fun sendAlarms() =
        shadowOf(alarmManager)
            .scheduledAlarms
            .filter { shadowOf(it.operation).savedIntent?.action == ScheduledSendReceiver.ACTION_SEND_SCHEDULED }

    @Test
    fun `update saves new text and time and moves the alarm`() =
        runTest {
            val original =
                ScheduledMessage(
                    id = "sched-1",
                    address = "+79990001122",
                    body = "Старый текст",
                    sendAtMillis = System.currentTimeMillis() + 3_600_000L,
                )
            store.messages.value = listOf(original)
            val viewModel = createViewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
            advanceUntilIdle()

            val newTime = System.currentTimeMillis() + 7_200_000L
            viewModel.update(original.copy(body = "Новый текст", sendAtMillis = newTime))
            advanceUntilIdle()

            val saved = store.messages.value.single()
            assertEquals("Новый текст", saved.body)
            assertEquals(newTime, saved.sendAtMillis)
            val alarm = sendAlarms().single()
            assertEquals(newTime, alarm.triggerAtTime)
        }

    @Test
    fun `blank text is ignored and keeps the alarm`() =
        runTest {
            val original =
                ScheduledMessage(
                    id = "sched-2",
                    address = "+79990001122",
                    body = "Текст",
                    sendAtMillis = System.currentTimeMillis() + 3_600_000L,
                )
            store.messages.value = listOf(original)
            val viewModel = createViewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
            advanceUntilIdle()
            viewModel.update(original.copy(body = "   "))

            assertEquals(
                "Текст",
                store.messages.value
                    .single()
                    .body,
            )
            assertEquals(0, sendAlarms().size)
        }

    @Test
    fun `update moves a scheduled message to another SIM and keeps it in the alarm`() =
        runTest {
            val original =
                ScheduledMessage(
                    id = "sched-3",
                    address = "+79990001122",
                    body = "Текст",
                    sendAtMillis = System.currentTimeMillis() + 3_600_000L,
                    subscriptionId = 1,
                )
            store.messages.value = listOf(original)
            val viewModel = createViewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
            advanceUntilIdle()

            viewModel.update(original.copy(subscriptionId = 2))
            advanceUntilIdle()

            assertEquals(
                2,
                store.messages.value
                    .single()
                    .subscriptionId,
            )
            val alarm = sendAlarms().single()
            val intent = shadowOf(alarm.operation).savedIntent
            assertEquals(2, intent.getIntExtra(ScheduledSendReceiver.EXTRA_SUBSCRIPTION_ID, -1))
        }
}
