package com.m4isper.messagesapp.data.forward

import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsForwardRulesStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `enabled flag and sim choice survive a new store instance`() =
        runTest {
            val store = SharedPrefsForwardRulesStore(context)
            val rules =
                ForwardRules(
                    listOf(
                        ForwardRule(
                            id = "r1",
                            sourcePattern = "+7999*",
                            keyword = "код",
                            target = "+79990005555",
                            enabled = false,
                            simChoice = ForwardSimChoice.DEFAULT,
                        ),
                    ),
                )

            store.setRules(rules)

            assertEquals(rules, SharedPrefsForwardRulesStore(context).observeRules().first())
        }

    @Test
    fun `corrupt json falls back to empty rules`() =
        runTest {
            context
                .getSharedPreferences("forward_rules", 0)
                .edit()
                .putString("rules", "not-json")
                .commit()

            assertEquals(ForwardRules(), SharedPrefsForwardRulesStore(context).observeRules().first())
        }
}
