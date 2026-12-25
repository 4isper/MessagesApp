package com.m4isper.messagesapp.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SearchFieldFocusTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `focus request expands the field and routes typing into the query`() {
        var expanded by mutableStateOf(false)
        var focusRequest by mutableStateOf(0)
        val queries = mutableListOf<String>()
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AppSearchField(
                    query = "",
                    expanded = expanded,
                    onQueryChange = { queries += it },
                    onExpandedChange = { expanded = it },
                    onClose = {},
                    focusRequest = focusRequest,
                )
            }
        }
        compose.onNodeWithTag("search_field").assertIsNotFocused()

        compose.runOnIdle {
            expanded = true
            focusRequest = 1
        }
        compose.waitForIdle()

        compose.onNodeWithTag("search_field").assertIsFocused()
        compose.onNodeWithTag("search_field").performTextInput("код")
        compose.waitForIdle()
        assertEquals(listOf("код"), queries)
    }

    @Test
    fun `field stays unfocused without a focus request`() {
        var expanded by mutableStateOf(true)
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                AppSearchField(
                    query = "",
                    expanded = expanded,
                    onQueryChange = {},
                    onExpandedChange = { expanded = it },
                    onClose = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("search_field").assertIsNotFocused()
    }
}
