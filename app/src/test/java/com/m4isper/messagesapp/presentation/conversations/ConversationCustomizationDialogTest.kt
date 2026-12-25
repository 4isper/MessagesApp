package com.m4isper.messagesapp.presentation.conversations

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConversationCustomizationDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `folder controls create select and delete folders`() {
        var selected: String? = "unset"
        var created: String? = null
        var deleted: String? = null
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationCustomizationDialog(
                    titlePlaceholder = "Анна",
                    current = ConversationCustomization(),
                    folders = listOf(ChatFolder("f1", "Семья")),
                    selectedFolderId = null,
                    onFolderSelected = { id -> selected = id },
                    onCreateFolder = { name -> created = name },
                    onDeleteFolder = { id -> deleted = id },
                    onSave = {},
                    onDismiss = {},
                )
            }
        }

        // На маленьком тестовом экране блок папок уходит за видимую часть диалога,
        // поэтому нажимаем и вводим текст через семантические действия.
        compose.onNodeWithTag("customize_folder_f1").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("f1", selected)

        compose.onNodeWithTag("customize_folder_none").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(null, selected)

        compose.onNodeWithTag("customize_folder_delete_f1").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("f1", deleted)

        compose.onNodeWithTag("customize_folder_new").performTextReplacement("Друзья")
        compose.waitForIdle()
        compose.onNodeWithTag("customize_folder_create").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("Друзья", created)
    }

    @Test
    fun `save returns the edited title and note`() {
        var saved: ConversationCustomization? = null
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ConversationCustomizationDialog(
                    titlePlaceholder = "Анна",
                    current = ConversationCustomization(title = "Аня", note = "Заметка"),
                    onSave = { value -> saved = value },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag("customize_name").performTextClearance()
        compose.onNodeWithTag("customize_name").performTextInput("Аня 2")
        compose.waitForIdle()
        compose.onNodeWithTag("customize_save").performClick()
        compose.waitForIdle()

        assertEquals("Аня 2", saved?.title)
        assertEquals("Заметка", saved?.note)
    }
}
