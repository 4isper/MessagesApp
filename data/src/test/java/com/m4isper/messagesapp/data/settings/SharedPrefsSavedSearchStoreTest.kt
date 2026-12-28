package com.m4isper.messagesapp.data.settings

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsSavedSearchStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `saved searches normalize dedupe keep newest first and survive a new instance`() =
        runTest {
            val store = SharedPrefsSavedSearchStore(context)
            store.add("  от:+7999   есть:вложение  ")
            store.add("непрочитанные")
            store.add("от:+7999 есть:вложение")
            store.add("   ")

            val restored = SharedPrefsSavedSearchStore(context).observeSavedSearches().first()
            assertEquals(listOf("непрочитанные", "от:+7999 есть:вложение"), restored)

            store.remove("НЕПРОЧИТАННЫЕ")
            assertEquals(listOf("от:+7999 есть:вложение"), store.observeSavedSearches().first())
        }

    @Test
    fun `store keeps at most ten saved searches`() =
        runTest {
            val store = SharedPrefsSavedSearchStore(context)
            repeat(12) { index -> store.add("запрос $index") }
            val saved = store.observeSavedSearches().first()
            assertEquals(10, saved.size)
            assertEquals("запрос 11", saved.first())
        }
}
