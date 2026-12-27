package com.m4isper.messagesapp.presentation.chat

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatSheetsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `attachment sheet exposes the contact option and clicks through`() {
        var contactClicks = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AttachmentSheet(
                    onPhoto = {},
                    onCamera = {},
                    onVoice = {},
                    onContact = { contactClicks += 1 },
                    onFile = {},
                    onSubject = {},
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag("attach_contact").performClick()

        assertEquals(1, contactClicks)
    }

    @Test
    fun `attachment sheet shows quick replies and send later when callbacks provided`() {
        var templatesClicks = 0
        var scheduleClicks = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AttachmentSheet(
                    onPhoto = {},
                    onCamera = {},
                    onVoice = {},
                    onContact = {},
                    onFile = {},
                    onSubject = {},
                    onTemplates = { templatesClicks += 1 },
                    onSchedule = { scheduleClicks += 1 },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag("attach_templates").performScrollTo().performClick()
        compose.onNodeWithTag("attach_schedule").performScrollTo().performClick()

        assertEquals(1, templatesClicks)
        assertEquals(1, scheduleClicks)
    }

    @Test
    fun `attachment sheet hides optional rows without callbacks`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AttachmentSheet(
                    onPhoto = {},
                    onCamera = {},
                    onVoice = {},
                    onContact = {},
                    onFile = {},
                    onSubject = {},
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag("attach_templates").assertDoesNotExist()
        compose.onNodeWithTag("attach_schedule").assertDoesNotExist()
    }
}
