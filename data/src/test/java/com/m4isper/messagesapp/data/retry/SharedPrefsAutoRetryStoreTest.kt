package com.m4isper.messagesapp.data.retry

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsAutoRetryStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `attempts are counted per message key and survive a new instance`() {
        val store = SharedPrefsAutoRetryStore(context)
        assertEquals(0, store.attempts("sms-42"))

        assertEquals(1, store.recordAttempt("sms-42"))
        assertEquals(2, store.recordAttempt("sms-42"))
        assertEquals(1, store.recordAttempt("mms-42"))

        val restored = SharedPrefsAutoRetryStore(context)
        assertEquals(2, restored.attempts("sms-42"))
        assertEquals(1, restored.attempts("mms-42"))
    }

    @Test
    fun `clear removes only the requested key`() {
        val store = SharedPrefsAutoRetryStore(context)
        store.recordAttempt("sms-42")
        store.recordAttempt("sms-43")

        store.clear("sms-42")

        assertEquals(0, store.attempts("sms-42"))
        assertEquals(1, store.attempts("sms-43"))
        assertEquals("sms-42", SharedPrefsAutoRetryStore.keyOf(42L, isMms = false))
        assertEquals("mms-42", SharedPrefsAutoRetryStore.keyOf(42L, isMms = true))
    }
}
