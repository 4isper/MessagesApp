package com.m4isper.messagesapp.presentation.common.permissions

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionGateTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `gate without restricted settings help shows only the buttons`() {
        var allowed = false
        var openedSettings = false
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                PermissionGate(
                    onAllow = { allowed = true },
                    onOpenSettings = { openedSettings = true },
                )
            }
        }

        compose.onNodeWithTag(PERMISSION_GATE_HELP_TAG).assertDoesNotExist()
        compose.onNodeWithTag(PERMISSION_GATE_ALLOW_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(PERMISSION_GATE_SETTINGS_TAG).performScrollTo().performClick()
        compose.waitForIdle()

        assertTrue(allowed)
        assertTrue(openedSettings)
    }

    @Test
    fun `gate with restricted settings help lists every step`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                PermissionGate(
                    onAllow = {},
                    onOpenSettings = {},
                    showRestrictedSettingsHelp = true,
                )
            }
        }

        compose.onNodeWithTag(PERMISSION_GATE_HELP_TAG).assertExists()
        compose.onNodeWithTag(PERMISSION_GATE_HELP_TAG).performScrollTo()
        listOf(
            R.string.permission_restricted_title,
            R.string.permission_restricted_step_open,
            R.string.permission_restricted_step_menu,
            R.string.permission_restricted_step_confirm,
            R.string.permission_restricted_note,
        ).forEach { res ->
            compose.onNodeWithText(context.getString(res)).assertExists()
        }
        compose.onNodeWithTag(PERMISSION_GATE_ALLOW_TAG).performScrollTo().assertIsDisplayed()
    }
}
