package com.m4isper.messagesapp.presentation.forward

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import com.m4isper.messagesapp.domain.usecase.ObserveForwardRulesUseCase
import com.m4isper.messagesapp.domain.usecase.SetForwardRulesUseCase
import com.m4isper.messagesapp.testing.FakeForwardRulesStore
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ForwardRulesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val store = FakeForwardRulesStore()

    private fun setScreen() {
        val viewModel =
            ForwardRulesViewModel(
                observeRules = ObserveForwardRulesUseCase(store),
                setRules = SetForwardRulesUseCase(store),
            )
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ForwardRulesScreen(onBack = {}, showBackButton = true, viewModel = viewModel)
            }
        }
    }

    @Test
    fun `add dialog saves a rule with the chosen sim`() {
        setScreen()

        compose.onNodeWithTag("forward_rule_add").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("forward_rule_save").assertIsNotEnabled()

        compose.onNodeWithTag("forward_rule_source").performTextInput("7999*")
        compose.onNodeWithTag("forward_rule_target").performTextInput("+79990005555")
        compose.waitForIdle()
        compose.onNodeWithTag("forward_rule_save").assertIsEnabled()
        compose.onNodeWithTag("forward_rule_sim_default").performClick()
        compose.onNodeWithTag("forward_rule_save").performClick()
        compose.waitForIdle()

        val rule =
            store.state.value.rules
                .single()
        assertEquals("7999*", rule.sourcePattern)
        assertEquals("+79990005555", rule.target)
        assertEquals(ForwardSimChoice.DEFAULT, rule.simChoice)
        assertTrue(rule.enabled)
        compose.onNodeWithTag("forward_rule_save").assertDoesNotExist()
        compose.onNodeWithTag("forward_rule_item").assertExists()
    }

    @Test
    fun `cancel closes the add dialog without saving`() {
        setScreen()

        compose.onNodeWithTag("forward_rule_add").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("forward_rule_source").performTextInput("7999*")
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()

        assertTrue(
            store.state.value.rules
                .isEmpty(),
        )
        compose.onNodeWithTag("forward_rule_save").assertDoesNotExist()
        compose.onNodeWithText("No forwarding rules yet").assertExists()
    }

    @Test
    fun `rule card shows sim label and toggles and deletes the rule`() {
        store.state.value =
            ForwardRules(
                rules =
                    listOf(
                        ForwardRule(
                            id = "r1",
                            sourcePattern = "7999*",
                            keyword = "",
                            target = "+79990005555",
                            enabled = true,
                            simChoice = ForwardSimChoice.DEFAULT,
                        ),
                    ),
            )
        setScreen()

        compose.onNodeWithText("SIM: Default SIM").assertExists()
        compose.onNodeWithText("+79990005555", substring = true).assertExists()

        compose.onNodeWithTag("forward_rule_enabled").performClick()
        compose.waitForIdle()
        assertFalse(
            store.state.value.rules
                .single()
                .enabled,
        )

        compose.onNodeWithTag("forward_rule_delete").performClick()
        compose.waitForIdle()
        assertTrue(
            store.state.value.rules
                .isEmpty(),
        )
        compose.onNodeWithTag("forward_rule_item").assertDoesNotExist()
        compose.onNodeWithText("No forwarding rules yet").assertExists()
    }
}
