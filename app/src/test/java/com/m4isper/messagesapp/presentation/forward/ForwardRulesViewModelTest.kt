package com.m4isper.messagesapp.presentation.forward

import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import com.m4isper.messagesapp.domain.usecase.ObserveForwardRulesUseCase
import com.m4isper.messagesapp.domain.usecase.SetForwardRulesUseCase
import com.m4isper.messagesapp.testing.FakeForwardRulesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForwardRulesViewModelTest {
    private val store = FakeForwardRulesStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ForwardRulesViewModel =
        ForwardRulesViewModel(
            observeRules = ObserveForwardRulesUseCase(store),
            setRules = SetForwardRulesUseCase(store),
        )

    private fun TestScope.collectState(viewModel: ForwardRulesViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
    }

    @Test
    fun `addRule normalizes mask and stores sim choice`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.addRule("  +7 999 *  ", " код ", " +79990005555 ", ForwardSimChoice.DEFAULT)
            advanceUntilIdle()

            val rule =
                store.state.value.rules
                    .single()
            assertEquals("7999*", rule.sourcePattern)
            assertEquals("код", rule.keyword)
            assertEquals("+79990005555", rule.target)
            assertEquals(ForwardSimChoice.DEFAULT, rule.simChoice)
            assertTrue(rule.enabled)
        }

    @Test
    fun `addRule ignores rules without condition or digits in target`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.addRule("", "  ", "+79990005555")
            viewModel.addRule("+7999*", "код", "абв")
            advanceUntilIdle()

            assertTrue(
                store.state.value.rules
                    .isEmpty(),
            )
        }

    @Test
    fun `setEnabled toggles rule and removeRule deletes it`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            viewModel.addRule("+7999*", "", "+79990005555")
            advanceUntilIdle()
            val id =
                store.state.value.rules
                    .single()
                    .id

            viewModel.setEnabled(id, enabled = false)
            advanceUntilIdle()
            assertFalse(
                store.state.value.rules
                    .single()
                    .enabled,
            )

            viewModel.setEnabled(id, enabled = true)
            advanceUntilIdle()
            assertTrue(
                store.state.value.rules
                    .single()
                    .enabled,
            )

            viewModel.removeRule(id)
            advanceUntilIdle()
            assertTrue(
                store.state.value.rules
                    .isEmpty(),
            )
        }
}
