package com.m4isper.messagesapp.data.spam

import com.m4isper.messagesapp.domain.model.SpamRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsSpamStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `rules default to empty and persist across instances`() =
        runTest {
            val store = SharedPrefsSpamStore(context)
            assertEquals(SpamRules(), store.observeSpamRules().first())

            val rules =
                SpamRules(
                    filterUnknownSenders = true,
                    keywords = setOf(" кредит ", "", "выигрыш"),
                    patterns = setOf("+7 (999) *", "abc", "900"),
                )
            store.setSpamRules(rules)

            val reopened = SharedPrefsSpamStore(context)
            val stored = reopened.observeSpamRules().first()
            assertEquals(SpamRules(true, setOf("кредит", "выигрыш"), setOf("7999*", "900")), stored)
        }

    @Test
    fun `addresses are deduplicated by digits and removable`() =
        runTest {
            val store = SharedPrefsSpamStore(context)

            store.setSpam("+7 999 000-00-02", spam = true)
            store.setSpam("79990000002", spam = true)
            store.setSpam("900", spam = true)

            assertEquals(setOf("+7 999 000-00-02", "900"), store.observeSpamAddresses().first())
            assertTrue(store.isSpam("+79990000002"))
            assertFalse(store.isSpam("+79990000003"))

            store.setSpam("8 (999) 000-00-02", spam = false)
            assertEquals(setOf("900"), store.observeSpamAddresses().first())
            assertFalse(store.isSpam("+79990000002"))
        }

    @Test
    fun `blank addresses are ignored`() =
        runTest {
            val store = SharedPrefsSpamStore(context)
            store.setSpam("   ", spam = true)
            assertTrue(store.observeSpamAddresses().first().isEmpty())
        }
}
