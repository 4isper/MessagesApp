package com.m4isper.messagesapp.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
class SettingsAboutTest {
    @get:Rule
    val compose = createComposeRule()

    private fun handlers(
        onOpenSupport: () -> Unit = {},
        onOpenSubScreen: (SettingsSubScreen) -> Unit = {},
    ) = SettingsMainHandlers(
        onOpenSheet = {},
        onOpenSubScreen = onOpenSubScreen,
        onAppLockClick = {},
        onChangePinClick = {},
        onSignatureTextClick = {},
        onImportClick = {},
        onPickSimSound = {},
        onAddWidgetClick = {},
        onSupportClick = onOpenSupport,
    )

    @Test
    fun `about rows expose links, licenses, support and copyright`() {
        var supportClicked = false
        var subScreen: SettingsSubScreen? = null
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                val rows =
                    aboutRows(
                        context = LocalContext.current,
                        handlers =
                            handlers(
                                onOpenSupport = { supportClicked = true },
                                onOpenSubScreen = { subScreen = it },
                            ),
                    )
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    rows.forEach { it.render() }
                }
            }
        }
        compose.waitForIdle()

        listOf(
            "app_version",
            "settings_developer_website",
            "settings_contact_developer",
            "settings_privacy_policy",
            "app_privacy_note",
            "settings_licenses",
            "settings_source_code",
            "settings_support_developer",
            "app_copyright",
        ).forEach { tag ->
            compose.onNodeWithTag(tag).assertExists()
        }

        compose.onNodeWithTag("settings_support_developer").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("settings_licenses").performScrollTo().performClick()
        compose.waitForIdle()

        assertTrue(supportClicked)
        assertEquals(SettingsSubScreen.LICENSES, subScreen)
    }

    @Test
    fun `support sheet shows both platforms and closes on pick`() {
        var dismissed = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                SupportSheet(onDismiss = { dismissed += 1 })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("settings_support_sheet").assertExists()
        compose.onNodeWithTag("settings_support_boosty").assertExists()
        compose.onNodeWithTag("settings_support_donationalerts").assertExists()
        compose.onNodeWithTag("settings_support_boosty").performClick()
        compose.waitForIdle()

        assertEquals(1, dismissed)
    }
}
