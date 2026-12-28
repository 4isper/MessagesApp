package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.m4isper.messagesapp.domain.model.MmsSlide
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MmsSlideshowTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `slides button opens the slideshow with caption and counter`() {
        val slides = listOf(MmsSlide(imagePartId = null, caption = "Первый слайд", durationMillis = 5_000L))
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                MmsAttachmentStrip(
                    attachments = emptyList(),
                    contentColor = Color.Black,
                    slides = slides,
                )
            }
        }

        compose.onNodeWithTag("mms_slides_open").assertExists().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("mms_slideshow").assertExists()
        compose.onNodeWithText("Slide 1 of 1").assertExists()
        compose.onNodeWithText("Первый слайд").assertExists()

        compose.onNodeWithTag("mms_slides_close").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("mms_slideshow").assertDoesNotExist()
    }
}
