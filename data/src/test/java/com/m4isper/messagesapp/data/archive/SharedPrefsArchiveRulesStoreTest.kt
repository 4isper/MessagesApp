package com.m4isper.messagesapp.data.archive

import com.m4isper.messagesapp.domain.model.ArchiveRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsArchiveRulesStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `rules are trimmed normalized and survive a new instance`() =
        runTest {
            val store = SharedPrefsArchiveRulesStore(context)
            store.setRules(ArchiveRules(keywords = setOf("  доставка  ", "   "), patterns = setOf("+7 (999) *", "abc")))

            val restored = SharedPrefsArchiveRulesStore(context).observeRules().first()
            assertEquals(setOf("доставка"), restored.keywords)
            assertEquals(setOf("7999*"), restored.patterns)
        }
}
