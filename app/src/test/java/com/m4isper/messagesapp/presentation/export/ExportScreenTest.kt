package com.m4isper.messagesapp.presentation.export

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupXmlUseCase
import com.m4isper.messagesapp.domain.usecase.BuildHtmlExportUseCase
import com.m4isper.messagesapp.domain.usecase.BuildTextExportUseCase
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
class ExportScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()

    private fun summary(
        threadId: Long,
        title: String,
        date: Long,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000$threadId", displayName = title, contactId = null)),
        snippet = "Привет",
        dateMillis = date,
        unreadCount = 0,
        messageCount = 1,
    )

    private fun setScreen() {
        val viewModel =
            ExportViewModel(
                observeConversations = ObserveConversationListUseCase(conversations, archive, block, flags, spam),
                buildBackupJson = BuildBackupJsonUseCase(conversations),
                buildBackupXml = BuildBackupXmlUseCase(conversations),
                buildTextExport = BuildTextExportUseCase(conversations),
                buildHtmlExport = BuildHtmlExportUseCase(conversations),
            )
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ExportScreen(onBack = {}, showBackButton = true, viewModel = viewModel)
            }
        }
    }

    @Test
    fun `settings only enables export without chats and hides the chat list`() {
        setScreen()

        compose.onNodeWithTag("export_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("export_chats_empty").assertExists()

        compose.onNodeWithTag("export_settings_only").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("export_confirm").assertIsEnabled()
        compose.onNodeWithTag("export_chats_empty").assertDoesNotExist()
        compose.onNodeWithTag("export_all_chats").assertDoesNotExist()

        compose.onNodeWithTag("export_settings_only").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("export_chats_empty").assertExists()
        compose.onNodeWithTag("export_confirm").assertIsNotEnabled()
    }

    @Test
    fun `search filters chats and the all row toggles selection`() {
        conversations.conversations.value =
            listOf(summary(1L, "Анна", 200L), summary(2L, "Борис", 100L))
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("export_search").performScrollTo().performTextInput("Борис")
        compose.waitForIdle()
        compose.onNodeWithTag("export_chat_2").assertExists()
        compose.onNodeWithTag("export_chat_1").assertDoesNotExist()

        compose.onNodeWithTag("export_search").performTextClearance()
        compose.waitForIdle()
        compose.onNodeWithTag("export_chat_1").assertExists()

        compose.onNodeWithTag("export_all_chats").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("export_confirm").assertIsNotEnabled()

        compose.onNodeWithTag("export_all_chats").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("export_confirm").assertIsEnabled()
    }

    @Test
    fun `switching to txt hides settings only and resets it`() {
        setScreen()
        compose.onNodeWithTag("export_settings_only").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("export_confirm").assertIsEnabled()

        compose.onNodeWithTag("export_format_txt").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("export_settings_only").assertDoesNotExist()
        compose.onNodeWithTag("export_text_hint").assertExists()
        compose.onNodeWithTag("export_confirm").assertIsNotEnabled()

        compose.onNodeWithTag("export_format_json").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("export_settings_only").assertExists()
    }

    @Test
    fun `html format shows its hint hides settings only and needs chats`() {
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("export_format_html").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("export_html_hint").assertExists()
        compose.onNodeWithTag("export_text_hint").assertDoesNotExist()
        compose.onNodeWithTag("export_settings_only").assertDoesNotExist()
        compose.onNodeWithTag("export_confirm").assertIsNotEnabled()

        compose.onNodeWithTag("export_format_json").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("export_settings_only").assertExists()
        compose.onNodeWithTag("export_html_hint").assertDoesNotExist()
    }
}
