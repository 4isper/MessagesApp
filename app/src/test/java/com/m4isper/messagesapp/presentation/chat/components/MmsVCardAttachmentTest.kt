package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.m4isper.messagesapp.domain.model.MmsAttachment
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Входящая vCard показывается кликабельным чипом контакта, а не строкой файла. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MmsVCardAttachmentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `vcard attachment becomes a clickable contact chip`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MmsAttachmentStrip(
                    attachments =
                        listOf(
                            MmsAttachment(partId = 77L, contentType = "text/x-vcard", fileName = "Anna.vcf"),
                            MmsAttachment(partId = 78L, contentType = "text/vcard", fileName = ""),
                        ),
                    contentColor = Color.Black,
                )
            }
        }

        compose.onNodeWithTag("mms_vcard_77").assertExists().assertHasClickAction()
        compose.onNodeWithText("Contact · Anna.vcf").assertExists()
        compose.onNodeWithTag("mms_vcard_78").assertExists()
        compose.onNodeWithText("Contact").assertExists()
        compose.onNodeWithTag("mms_attachment_77").assertDoesNotExist()
    }
}
