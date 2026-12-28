package com.m4isper.messagesapp.presentation.scheduled

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.data.scheduled.SharedPrefsScheduledStore
import com.m4isper.messagesapp.domain.model.ScheduledAttachment
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadMmsAttachmentUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.UpdateScheduledMessageUseCase
import com.m4isper.messagesapp.presentation.chat.ScheduledSendAlarmScheduler
import com.m4isper.messagesapp.testing.FakeMmsAttachmentLoader
import com.m4isper.messagesapp.testing.FakeSettingsStore
import com.m4isper.messagesapp.testing.FakeSimRepository
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScheduledScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = RuntimeEnvironment.getApplication()
    private val store = SharedPrefsScheduledStore(context)

    private fun seed(message: ScheduledMessage) = runBlocking { store.add(message) }

    private fun stored(): List<ScheduledMessage> = runBlocking { store.observeScheduledMessages().first() }

    private fun setScreen() {
        val viewModel =
            ScheduledViewModel(
                observeScheduled = ObserveScheduledMessagesUseCase(store),
                cancelScheduled = CancelScheduledMessageUseCase(store),
                updateScheduled = UpdateScheduledMessageUseCase(store),
                alarmScheduler = ScheduledSendAlarmScheduler(context),
                loadSims = LoadSimsUseCase(FakeSimRepository()),
                loadMmsAttachment = LoadMmsAttachmentUseCase(FakeMmsAttachmentLoader()),
                attachmentFiles = ScheduledAttachmentFiles(context),
                observeSettings = ObserveSettingsUseCase(FakeSettingsStore()),
            )
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ScheduledScreen(onBack = {}, showBackButton = true, viewModel = viewModel)
            }
        }
    }

    private fun message(
        id: String = "m1",
        subject: String = "Тема",
        attachments: List<ScheduledAttachment> = emptyList(),
        body: String = "",
    ) = ScheduledMessage(
        id = id,
        address = "+79990001122",
        body = body,
        sendAtMillis = System.currentTimeMillis() + 3_600_000L,
        subject = subject,
        attachments = attachments,
    )

    @Test
    fun `edit dialog saves a new subject`() {
        seed(message())
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("scheduled_item").assertExists()
        compose.onNodeWithText("Subject: Тема").assertExists()

        compose.onNodeWithTag("scheduled_item_edit").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("scheduled_edit_subject").performTextClearance()
        compose.onNodeWithTag("scheduled_edit_subject").performTextInput("Новая тема")
        compose.waitForIdle()
        compose.onNodeWithTag("scheduled_edit_save").performClick()
        compose.waitForIdle()

        assertEquals("Новая тема", stored().single().subject)
        compose.onNodeWithTag("scheduled_edit_save").assertDoesNotExist()
        compose.onNodeWithText("Subject: Новая тема").assertExists()
    }

    @Test
    fun `removing an attachment in the edit dialog deletes its file`() {
        val dir = File(context.filesDir, "scheduled_mms/m1").apply { mkdirs() }
        val file = File(dir, "photo.jpg").apply { writeBytes(ByteArray(16)) }
        val attachment = ScheduledAttachment("image/jpeg", "photo.jpg", file.absolutePath, 16L)
        seed(message(attachments = listOf(attachment)))
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithText("Attachments: 1").assertExists()
        compose.onNodeWithTag("scheduled_item_edit").performClick()
        compose.waitForIdle()
        // На маленьком тестовом экране кнопка вложения уходит за край диалога, поэтому
        // нажимаем через семантическое действие, а не координатным тапом.
        compose.onNodeWithTag("scheduled_edit_remove_attachment").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertTrue(stored().single().attachments.isEmpty())
        assertFalse(file.exists())
        compose.onNodeWithText("Attachments: 1").assertDoesNotExist()
    }

    @Test
    fun `cancel removes the scheduled message and shows the empty state`() {
        seed(message(body = "Текст"))
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("scheduled_item_cancel").performClick()
        compose.waitForIdle()

        assertTrue(stored().isEmpty())
        compose.onNodeWithTag("scheduled_item").assertDoesNotExist()
        compose.onNodeWithText("No scheduled messages").assertExists()
    }
}
