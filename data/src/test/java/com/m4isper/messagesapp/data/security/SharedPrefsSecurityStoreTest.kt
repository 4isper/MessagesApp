package com.m4isper.messagesapp.data.security

import com.m4isper.messagesapp.domain.security.hashPin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsSecurityStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `lock pin and biometrics survive a new store instance`() =
        runBlocking {
            val store = SharedPrefsSecurityStore(context)
            store.setAppLock(enabled = true, pinHash = hashPin("1234"))
            store.setBiometrics(true)
            store.setSecureWindow(true)

            val restored = SharedPrefsSecurityStore(context).observeSecurity().first()

            assertTrue(restored.appLockEnabled)
            assertEquals(hashPin("1234"), restored.pinHash)
            assertTrue(restored.appLockBiometrics)
            assertTrue(restored.secureWindow)
        }

    @Test
    fun `disabling lock clears pin and biometrics`() =
        runBlocking {
            val store = SharedPrefsSecurityStore(context)
            store.setAppLock(enabled = true, pinHash = hashPin("1234"))
            store.setBiometrics(true)

            store.setAppLock(enabled = false, pinHash = "")

            val disabled = SharedPrefsSecurityStore(context).observeSecurity().first()
            assertFalse(disabled.appLockEnabled)
            assertEquals("", disabled.pinHash)
            assertFalse(disabled.appLockBiometrics)
        }

    @Test
    fun `biometrics cannot be enabled without an active lock`() =
        runBlocking {
            val store = SharedPrefsSecurityStore(context)
            store.setBiometrics(true)
            assertFalse(store.observeSecurity().first().appLockBiometrics)
        }
}
