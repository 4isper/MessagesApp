package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatComposerTrayTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `reply chip shows quote and cancel invokes callback`() {
        var cancels = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatComposerTray(
                    replyTo = ReplyPreview(sender = "Анна", text = "Привет"),
                    onCancelReply = { cancels += 1 },
                    attachments = emptyList(),
                    onRemoveAttachment = {},
                    subject = "",
                    subjectEditing = false,
                    onSubjectChange = {},
                    onSubjectEditingDone = {},
                    onSubjectChipClick = {},
                    onHideSubject = {},
                    subjectFocusRequester = null,
                    scheduled = emptyList(),
                    onCancelScheduled = {},
                    suggestions = emptyList(),
                    onSuggestion = {},
                )
            }
        }
        compose.onNodeWithText("Анна: Привет").assertIsDisplayed()
        compose.onNodeWithTag("chat_reply_cancel").performClick()
        assertEquals(1, cancels)
    }

    @Test
    fun `subject chip opens editor and removes subject`() {
        var edits = 0
        var hides = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatComposerTray(
                    replyTo = null,
                    onCancelReply = {},
                    attachments = emptyList(),
                    onRemoveAttachment = {},
                    subject = "Поездка",
                    subjectEditing = false,
                    onSubjectChange = {},
                    onSubjectEditingDone = {},
                    onSubjectChipClick = { edits += 1 },
                    onHideSubject = { hides += 1 },
                    subjectFocusRequester = null,
                    scheduled = emptyList(),
                    onCancelScheduled = {},
                    suggestions = emptyList(),
                    onSuggestion = {},
                )
            }
        }
        compose.onNodeWithText("Subject: Поездка").assertIsDisplayed()
        compose
            .onNodeWithTag("chat_subject_chip")
            .assertIsDisplayed()
            .performTouchInput { click(Offset(8f, height / 2f)) }
        assertEquals(1, edits)
        compose.onNodeWithTag("chat_subject_close").assertIsDisplayed().performClick()
        assertEquals(1, hides)
    }

    @Test
    fun `subject editor shows field while editing`() {
        var hides = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatComposerTray(
                    replyTo = null,
                    onCancelReply = {},
                    attachments = emptyList(),
                    onRemoveAttachment = {},
                    subject = "",
                    subjectEditing = true,
                    onSubjectChange = {},
                    onSubjectEditingDone = {},
                    onSubjectChipClick = {},
                    onHideSubject = { hides += 1 },
                    subjectFocusRequester = null,
                    scheduled = emptyList(),
                    onCancelScheduled = {},
                    suggestions = emptyList(),
                    onSuggestion = {},
                )
            }
        }
        compose.onNodeWithTag("chat_subject").assertIsDisplayed()
        compose.onNodeWithTag("chat_subject_close").performClick()
        assertEquals(1, hides)
    }

    @Test
    fun `attachment chip shows file name and removes by index`() {
        var removed = -1
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatComposerTray(
                    replyTo = null,
                    onCancelReply = {},
                    attachments =
                        listOf(
                            MmsAttachmentDraft("text/plain", "note.txt", byteArrayOf(1)),
                            MmsAttachmentDraft("text/plain", "second.txt", byteArrayOf(2)),
                        ),
                    onRemoveAttachment = { removed = it },
                    subject = "",
                    subjectEditing = false,
                    onSubjectChange = {},
                    onSubjectEditingDone = {},
                    onSubjectChipClick = {},
                    onHideSubject = {},
                    subjectFocusRequester = null,
                    scheduled = emptyList(),
                    onCancelScheduled = {},
                    suggestions = emptyList(),
                    onSuggestion = {},
                )
            }
        }
        compose.onNodeWithText("note.txt").assertIsDisplayed()
        compose.onNodeWithTag("draft_attachment_remove_1").performClick()
        assertEquals(1, removed)
    }

    @Test
    fun `scheduled chip shows body and cancels by id`() {
        var cancelled: String? = null
        val item =
            ScheduledMessage(
                id = "s1",
                address = "+7999",
                body = "Позвонить",
                sendAtMillis = System.currentTimeMillis() + 3_600_000L,
            )
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatComposerTray(
                    replyTo = null,
                    onCancelReply = {},
                    attachments = emptyList(),
                    onRemoveAttachment = {},
                    subject = "",
                    subjectEditing = false,
                    onSubjectChange = {},
                    onSubjectEditingDone = {},
                    onSubjectChipClick = {},
                    onHideSubject = {},
                    subjectFocusRequester = null,
                    scheduled = listOf(item),
                    onCancelScheduled = { cancelled = it },
                    suggestions = emptyList(),
                    onSuggestion = {},
                )
            }
        }
        compose.onNodeWithText("Позвонить", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("scheduled_cancel").performClick()
        assertEquals("s1", cancelled)
    }

    @Test
    fun `template suggestion invokes pick`() {
        var picked: String? = null
        val template = MessageTemplate(id = "t1", text = "Спасибо")
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatComposerTray(
                    replyTo = null,
                    onCancelReply = {},
                    attachments = emptyList(),
                    onRemoveAttachment = {},
                    subject = "",
                    subjectEditing = false,
                    onSubjectChange = {},
                    onSubjectEditingDone = {},
                    onSubjectChipClick = {},
                    onHideSubject = {},
                    subjectFocusRequester = null,
                    scheduled = emptyList(),
                    onCancelScheduled = {},
                    suggestions = listOf(template),
                    onSuggestion = { picked = it.id },
                )
            }
        }
        compose.onNodeWithTag("template_suggestion_0").performClick()
        assertEquals("t1", picked)
    }

    @Test
    fun `scheduled chip time hides date for today and adds date otherwise`() {
        val zone = ZoneId.of("UTC")
        val locale = Locale.ENGLISH
        val now = ZonedDateTime.of(2026, 12, 27, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        val today = ZonedDateTime.of(2026, 12, 27, 18, 30, 0, 0, zone).toInstant().toEpochMilli()
        val nextDay = ZonedDateTime.of(2026, 12, 28, 9, 15, 0, 0, zone).toInstant().toEpochMilli()

        assertEquals("18:30", scheduledChipTime(today, now, zone, locale, "HH:mm"))
        assertEquals("28 Dec, 09:15", scheduledChipTime(nextDay, now, zone, locale, "HH:mm"))
    }

    @Test
    fun `voice attachment chip shows formatted duration`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatComposerTray(
                    replyTo = null,
                    onCancelReply = {},
                    attachments =
                        listOf(
                            MmsAttachmentDraft(
                                contentType = "audio/mp4",
                                fileName = "voice_123.m4a",
                                data = byteArrayOf(1),
                                durationSeconds = 7,
                            ),
                        ),
                    onRemoveAttachment = {},
                    subject = "",
                    subjectEditing = false,
                    onSubjectChange = {},
                    onSubjectEditingDone = {},
                    onSubjectChipClick = {},
                    onHideSubject = {},
                    subjectFocusRequester = null,
                    scheduled = emptyList(),
                    onCancelScheduled = {},
                    suggestions = emptyList(),
                    onSuggestion = {},
                )
            }
        }
        compose.onNodeWithText("Voice message · 0:07").assertIsDisplayed()
    }

    @Test
    fun `attaching shows loading chip`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatComposerTray(
                    replyTo = null,
                    onCancelReply = {},
                    attachments = emptyList(),
                    onRemoveAttachment = {},
                    subject = "",
                    subjectEditing = false,
                    onSubjectChange = {},
                    onSubjectEditingDone = {},
                    onSubjectChipClick = {},
                    onHideSubject = {},
                    subjectFocusRequester = null,
                    scheduled = emptyList(),
                    onCancelScheduled = {},
                    suggestions = emptyList(),
                    onSuggestion = {},
                    isAttaching = true,
                )
            }
        }
        compose.onNodeWithTag("draft_attachment_loading").assertIsDisplayed()
        compose.onNodeWithText("Adding…").assertIsDisplayed()
    }
}
