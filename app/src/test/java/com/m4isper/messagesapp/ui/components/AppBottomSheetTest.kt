package com.m4isper.messagesapp.ui.components

import androidx.compose.material3.Text
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppBottomSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `escape closes the bottom sheet`() {
        var dismissed = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AppBottomSheet(onDismissRequest = { dismissed += 1 }) {
                    Text("Содержимое листа")
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag(BOTTOM_SHEET_TAG).performKeyInput {
            pressKey(Key.Escape)
        }
        compose.waitForIdle()

        assertEquals(1, dismissed)
    }
}
