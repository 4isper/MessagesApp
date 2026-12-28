package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatFolderAssignDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `picking a folder or none reports the choice and cancel dismisses`() {
        var picked: String? = "unset"
        var dismissed = false
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatFolderAssignDialog(
                    folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа")),
                    onPick = { id -> picked = id },
                    onDismiss = { dismissed = true },
                )
            }
        }

        compose.onNodeWithText("Семья").assertExists()
        compose.onNodeWithText("Работа").assertExists()

        compose.onNodeWithTag("folder_assign_f1").performClick()
        assertEquals("f1", picked)

        compose.onNodeWithTag("folder_assign_none").performClick()
        assertEquals(null, picked)

        compose.onNodeWithText("Cancel").performClick()
        assertTrue(dismissed)
    }
}
