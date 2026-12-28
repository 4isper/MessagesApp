package com.m4isper.messagesapp.presentation.scheduled

import android.app.AlarmManager
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad
import com.m4isper.messagesapp.domain.model.ScheduledAttachment
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadMmsAttachmentUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.UpdateScheduledMessageUseCase
import com.m4isper.messagesapp.presentation.chat.ScheduledMmsExtras
import com.m4isper.messagesapp.presentation.chat.ScheduledSendAlarmScheduler
import com.m4isper.messagesapp.presentation.chat.ScheduledSendReceiver
import com.m4isper.messagesapp.testing.FakeMmsAttachmentLoader
import com.m4isper.messagesapp.testing.FakeSettingsStore
import com.m4isper.messagesapp.testing.FakeSimRepository
import com.m4isper.messagesapp.testing.operationIntent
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScheduledViewModelTest {
    private val context = RuntimeEnvironment.getApplication()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val attachmentLoader = FakeMmsAttachmentLoader()
    private val settingsStore = FakeSettingsStore()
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
            loadMmsAttachment = LoadMmsAttachmentUseCase(attachmentLoader),
            attachmentFiles = ScheduledAttachmentFiles(context),
            observeSettings = ObserveSettingsUseCase(settingsStore),
        )

    private fun sendAlarms() =
        shadowOf(alarmManager)
            .scheduledAlarms
            .filter {
                shadowOf(
                    it.operationIntent(),
                ).savedIntent?.action == ScheduledSendReceiver.ACTION_SEND_SCHEDULED
            }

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
            assertEquals(newTime, alarm.triggerAtMs)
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
            val intent = shadowOf(alarm.operationIntent()).savedIntent
            assertEquals(2, intent.getIntExtra(ScheduledSendReceiver.EXTRA_SUBSCRIPTION_ID, -1))
        }

    @Test
    fun `add attachment saves file and re-arms the alarm with mms extras`() =
        runTest {
            val original =
                ScheduledMessage(
                    id = "sched-4",
                    address = "+79990001122",
                    body = "",
                    sendAtMillis = System.currentTimeMillis() + 3_600_000L,
                    subject = "Тема",
                )
            store.messages.value = listOf(original)
            attachmentLoader.results["content://photo"] =
                MmsAttachmentLoad.Loaded(
                    MmsAttachmentDraft(contentType = "image/jpeg", fileName = "photo.jpg", data = ByteArray(2048)),
                )
            val viewModel = createViewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
            advanceUntilIdle()

            var result: Boolean? = null
            viewModel.addAttachment("sched-4", "content://photo") { result = it }
            advanceUntilIdle()

            assertEquals(true, result)
            val saved = store.messages.value.single()
            val attachment = saved.attachments.single()
            assertEquals("photo.jpg", attachment.fileName)
            assertEquals(2048L, attachment.sizeBytes)
            assertTrue(File(attachment.filePath).isFile)
            val intent = shadowOf(sendAlarms().single().operationIntent()).savedIntent
            val decoded =
                ScheduledMmsExtras.decode(
                    intent.getStringArrayListExtra(ScheduledSendReceiver.EXTRA_ATTACHMENTS),
                )
            assertEquals(listOf(attachment.copy(sizeBytes = 0L)), decoded)
        }

    @Test
    fun `add attachment reports failure when loading fails and leaves message untouched`() =
        runTest {
            val original =
                ScheduledMessage(
                    id = "sched-5",
                    address = "+79990001122",
                    body = "Текст",
                    sendAtMillis = System.currentTimeMillis() + 3_600_000L,
                )
            store.messages.value = listOf(original)
            val viewModel = createViewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
            advanceUntilIdle()

            var result: Boolean? = null
            viewModel.addAttachment("sched-5", "content://broken") { result = it }
            advanceUntilIdle()

            assertEquals(false, result)
            assertEquals(original, store.messages.value.single())
            assertTrue(sendAlarms().isEmpty())
        }

    @Test
    fun `remove attachment keeps subject-only mms and re-arms the alarm`() =
        runTest {
            val file =
                File(context.filesDir, "scheduled_mms/sched-6/0_photo.jpg").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(1))
                }
            val attachment = ScheduledAttachment("image/jpeg", "photo.jpg", file.absolutePath, 1L)
            val original =
                ScheduledMessage(
                    id = "sched-6",
                    address = "+79990001122",
                    body = "",
                    sendAtMillis = System.currentTimeMillis() + 3_600_000L,
                    subject = "Тема",
                    attachments = listOf(attachment),
                )
            store.messages.value = listOf(original)
            val viewModel = createViewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
            advanceUntilIdle()

            viewModel.removeAttachment("sched-6", file.absolutePath)
            advanceUntilIdle()

            val saved = store.messages.value.single()
            assertTrue(saved.attachments.isEmpty())
            assertEquals("Тема", saved.subject)
            val intent = shadowOf(sendAlarms().single().operationIntent()).savedIntent
            assertEquals(null, intent.getStringArrayListExtra(ScheduledSendReceiver.EXTRA_ATTACHMENTS))
        }
}
