package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.LockTimeout
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.SecurityStore
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.domain.security.isValidPin
import com.m4isper.messagesapp.domain.usecase.ChangeAppLockPinUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockBiometricsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetHideNotificationPreviewsUseCase
import com.m4isper.messagesapp.domain.usecase.SetLockTimeoutUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SecurityTest {
    private class FakeSecurityStore : SecurityStore {
        val state = MutableStateFlow(AppSecurity())

        override fun observeSecurity(): Flow<AppSecurity> = state

        override suspend fun setAppLock(
            enabled: Boolean,
            pinHash: String,
        ) {
            state.value = state.value.copy(appLockEnabled = enabled, pinHash = pinHash)
        }

        override suspend fun setSecureWindow(enabled: Boolean) {
            state.value = state.value.copy(secureWindow = enabled)
        }

        override suspend fun setBiometrics(enabled: Boolean) {
            state.value = state.value.copy(appLockBiometrics = enabled && state.value.appLockEnabled)
        }

        override suspend fun setLockTimeout(seconds: Int) {
            state.value = state.value.copy(lockTimeoutSeconds = seconds)
        }

        override suspend fun setHideNotificationPreviews(enabled: Boolean) {
            state.value = state.value.copy(hideNotificationPreviews = enabled)
        }
    }

    private class FakeFlagsStore : ConversationFlagsStore {
        val state = MutableStateFlow(ConversationFlags())

        override fun observeFlags(): Flow<ConversationFlags> = state

        override suspend fun setPinned(
            threadId: Long,
            pinned: Boolean,
        ) = Unit

        override suspend fun setMuted(
            threadId: Long,
            muted: Boolean,
        ) = Unit

        override suspend fun muteUntil(
            threadId: Long,
            untilMillis: Long,
        ) = Unit

        override suspend fun setSoundUri(
            threadId: Long,
            uri: String?,
        ) = Unit

        override suspend fun setVibration(
            threadId: Long,
            enabled: Boolean,
        ) = Unit

        override suspend fun setLocked(
            threadId: Long,
            locked: Boolean,
        ) {
            val current = state.value
            val next = if (locked) current.lockedThreadIds + threadId else current.lockedThreadIds - threadId
            state.value = current.copy(lockedThreadIds = next)
        }

        override suspend fun clearLocked() {
            state.value = state.value.copy(lockedThreadIds = emptySet())
        }

        override suspend fun snoozeUntil(
            threadId: Long,
            untilMillis: Long,
        ) = Unit

        override suspend fun clearSnooze(threadId: Long) = Unit

        override suspend fun setAutoReply(
            threadId: Long,
            enabled: Boolean,
        ) = Unit

        override suspend fun setHidePreview(
            threadId: Long,
            hidden: Boolean,
        ) = Unit

        override suspend fun setAutoReplyText(
            threadId: Long,
            text: String?,
        ) = Unit

        override suspend fun prune(existingThreadIds: Set<Long>) = Unit
    }

    private fun flagsStore(): FakeFlagsStore = FakeFlagsStore()

    @Test
    fun `pin validation accepts only four digits`() {
        assertTrue(isValidPin("1234"))
        assertFalse(isValidPin("123"))
        assertFalse(isValidPin("12a4"))
        assertFalse(isValidPin("12345"))
    }

    @Test
    fun `hash is deterministic and hides the pin`() {
        assertEquals(hashPin("1234"), hashPin("1234"))
        assertNotEquals(hashPin("1234"), hashPin("4321"))
        assertFalse(hashPin("1234").contains("1234"))
    }

    @Test
    fun `enabling app lock stores hash and disabling clears it`() =
        runTest {
            val store = FakeSecurityStore()
            val setAppLock = SetAppLockUseCase(store, flagsStore())

            setAppLock(enabled = true, pin = "1234")
            val enabled = store.observeSecurity().first()
            assertTrue(enabled.appLockEnabled)
            assertEquals(hashPin("1234"), enabled.pinHash)

            setAppLock(enabled = true, pin = "12")
            assertEquals(hashPin("1234"), store.observeSecurity().first().pinHash)

            setAppLock(enabled = false)
            val disabled = store.observeSecurity().first()
            assertFalse(disabled.appLockEnabled)
            assertEquals("", disabled.pinHash)
        }

    @Test
    fun `change pin requires the current pin and rejects malformed new pins`() =
        runTest {
            val store = FakeSecurityStore()
            SetAppLockUseCase(store, flagsStore())(enabled = true, pin = "1234")
            val changePin = ChangeAppLockPinUseCase(store)

            assertFalse(changePin(currentPin = "0000", newPin = "5678"))
            assertEquals(hashPin("1234"), store.observeSecurity().first().pinHash)

            assertFalse(changePin(currentPin = "1234", newPin = "56"))
            assertEquals(hashPin("1234"), store.observeSecurity().first().pinHash)

            assertTrue(changePin(currentPin = "1234", newPin = "5678"))
            assertEquals(hashPin("5678"), store.observeSecurity().first().pinHash)
        }

    @Test
    fun `biometrics require an enabled lock`() =
        runTest {
            val store = FakeSecurityStore()
            val setBiometrics = SetAppLockBiometricsUseCase(store)

            setBiometrics(true)
            assertFalse(store.observeSecurity().first().appLockBiometrics)

            SetAppLockUseCase(store, flagsStore())(enabled = true, pin = "1234")
            setBiometrics(true)
            assertTrue(store.observeSecurity().first().appLockBiometrics)
        }

    @Test
    fun `disabling app lock clears chat locks so they do not become unreachable`() =
        runTest {
            val store = FakeSecurityStore()
            val flags = flagsStore()
            val setAppLock = SetAppLockUseCase(store, flags)

            setAppLock(enabled = true, pin = "1234")
            flags.setLocked(7L, locked = true)
            setAppLock(enabled = false)

            assertFalse(flags.observeFlags().first().isLocked(7L))
        }

    @Test
    fun `lock timeout accepts only supported options and previews toggle independently`() =
        runTest {
            val store = FakeSecurityStore()
            val setLockTimeout = SetLockTimeoutUseCase(store)
            val setHidePreviews = SetHideNotificationPreviewsUseCase(store)

            setLockTimeout(LockTimeout.AFTER_5_MIN)
            assertEquals(LockTimeout.AFTER_5_MIN, store.observeSecurity().first().lockTimeoutSeconds)

            setLockTimeout(42)
            assertEquals(LockTimeout.IMMEDIATELY, store.observeSecurity().first().lockTimeoutSeconds)

            setHidePreviews(true)
            val security = store.observeSecurity().first()
            assertTrue(security.hideNotificationPreviews)
            assertFalse(security.secureWindow)
        }
}
