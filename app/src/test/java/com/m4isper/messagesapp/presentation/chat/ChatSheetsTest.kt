package com.m4isper.messagesapp.presentation.chat

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
}
