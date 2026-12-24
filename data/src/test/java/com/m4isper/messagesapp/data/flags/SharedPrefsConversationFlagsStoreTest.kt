package com.m4isper.messagesapp.data.flags

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsConversationFlagsStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `sound and vibration are stored per thread and survive a new instance`() =
        runTest {
            val store = SharedPrefsConversationFlagsStore(context)
            store.setSoundUri(7L, "content://media/ringtone/1")
            store.setSoundUri(8L, "content://media/ringtone/2")
            store.setVibration(7L, enabled = false)

            assertEquals("content://media/ringtone/1", store.observeFlags().first().soundUri(7L))
            assertEquals("content://media/ringtone/2", store.observeFlags().first().soundUri(8L))
            assertTrue(store.observeFlags().first().isVibrationOff(7L))
            assertFalse(store.observeFlags().first().isVibrationOff(8L))

            val restored = SharedPrefsConversationFlagsStore(context).observeFlags().first()
            assertEquals("content://media/ringtone/1", restored.soundUri(7L))
            assertEquals("content://media/ringtone/2", restored.soundUri(8L))
            assertTrue(restored.isVibrationOff(7L))
        }

    @Test
    fun `clearing sound and enabling vibration remove overrides`() =
        runTest {
            val store = SharedPrefsConversationFlagsStore(context)
            store.setSoundUri(7L, "content://media/ringtone/1")
            store.setVibration(7L, enabled = false)

            store.setSoundUri(7L, null)
            store.setVibration(7L, enabled = true)

            assertNull(store.observeFlags().first().soundUri(7L))
            assertFalse(store.observeFlags().first().isVibrationOff(7L))
        }

    @Test
    fun `locked threads survive a new instance and clearLocked unlocks all`() =
        runTest {
            val store = SharedPrefsConversationFlagsStore(context)
            store.setLocked(7L, locked = true)
            store.setLocked(8L, locked = true)

            assertTrue(store.observeFlags().first().isLocked(7L))
            val restored = SharedPrefsConversationFlagsStore(context).observeFlags().first()
            assertTrue(restored.isLocked(7L))
            assertTrue(restored.isLocked(8L))

            store.setLocked(7L, locked = false)
            assertFalse(store.observeFlags().first().isLocked(7L))
            assertTrue(store.observeFlags().first().isLocked(8L))

            store.clearLocked()
            val cleared = SharedPrefsConversationFlagsStore(context).observeFlags().first()
            assertTrue(cleared.lockedThreadIds.isEmpty())
        }
}
