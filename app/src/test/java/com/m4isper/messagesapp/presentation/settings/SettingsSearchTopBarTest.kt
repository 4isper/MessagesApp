package com.m4isper.messagesapp.presentation.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.presentation.settings.components.SettingsSearchTopBar
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsSearchTopBarTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `empty query focuses the field and routes typing to the query owner`() {
        var query by mutableStateOf("")
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                SettingsSearchTopBar(
                    query = query,
                    onQueryChange = { query = it },
                    onClose = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("settings_search").assertIsFocused()

        compose.onNodeWithTag("settings_search").performTextInput("quiet")
        compose.waitForIdle()

        assertEquals("quiet", query)
    }

    @Test
    fun `clear button empties the query`() {
        var query by mutableStateOf("backup")
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                SettingsSearchTopBar(
                    query = query,
                    onQueryChange = { query = it },
                    onClose = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("settings_search_clear").assertIsDisplayed().performClick()
        compose.waitForIdle()

        assertEquals("", query)
        compose.onNodeWithTag("settings_search_clear").assertDoesNotExist()
    }

    @Test
    fun `back arrow closes search`() {
        var closes = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                SettingsSearchTopBar(
                    query = "",
                    onQueryChange = {},
                    onClose = { closes += 1 },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("settings_search_back").performClick()
        compose.waitForIdle()

        assertEquals(1, closes)
    }

    @Test
    fun `restored query does not pull the keyboard over results`() {
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                SettingsSearchTopBar(
                    query = "backup",
                    onQueryChange = {},
                    onClose = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("settings_search").assertIsNotFocused()
    }
}
