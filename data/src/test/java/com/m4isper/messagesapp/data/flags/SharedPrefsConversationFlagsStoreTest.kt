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

    @Test
    fun `timed mute survives a new instance and permanent mute clears the timer`() =
        runTest {
            val store = SharedPrefsConversationFlagsStore(context)
            val until = System.currentTimeMillis() + 3_600_000L
            store.muteUntil(7L, until)

            val restored = SharedPrefsConversationFlagsStore(context).observeFlags().first()
            assertTrue(restored.isMuted(7L))
            assertEquals(until, restored.mutedUntilMillis[7L])
            assertFalse(restored.isMuted(7L, nowMillis = until))
            assertFalse(restored.isMuted(8L))

            store.setMuted(7L, muted = true)
            assertTrue(
                store
                    .observeFlags()
                    .first()
                    .mutedUntilMillis
                    .isEmpty(),
            )
            assertTrue(store.observeFlags().first().isMuted(7L, nowMillis = Long.MAX_VALUE / 2))

            store.setMuted(7L, muted = false)
            store.muteUntil(7L, until)
            store.setMuted(7L, muted = false)
            assertTrue(
                store
                    .observeFlags()
                    .first()
                    .mutedUntilMillis
                    .isEmpty(),
            )
            assertFalse(store.observeFlags().first().isMuted(7L))
        }

    @Test
    fun `snooze survives a new instance and clearing brings the chat back`() =
        runTest {
            val store = SharedPrefsConversationFlagsStore(context)
            val until = System.currentTimeMillis() + 3_600_000L
            store.snoozeUntil(7L, until)

            assertTrue(store.observeFlags().first().isSnoozed(7L))
            assertFalse(store.observeFlags().first().isSnoozed(8L))
            val restored = SharedPrefsConversationFlagsStore(context).observeFlags().first()
            assertTrue(restored.isSnoozed(7L))
            assertEquals(until, restored.snoozedUntilMillis[7L])
            assertFalse(restored.isSnoozed(7L, nowMillis = until))

            store.clearSnooze(7L)
            assertTrue(
                store
                    .observeFlags()
                    .first()
                    .snoozedUntilMillis
                    .isEmpty(),
            )
            assertFalse(SharedPrefsConversationFlagsStore(context).observeFlags().first().isSnoozed(7L))
        }

    @Test
    fun `per-chat auto-reply and hidden preview survive a new instance and toggle back`() =
        runTest {
            val store = SharedPrefsConversationFlagsStore(context)
            assertFalse(store.observeFlags().first().isAutoReplyOff(7L))
            assertFalse(store.observeFlags().first().hidesPreview(7L))

            store.setAutoReply(7L, enabled = false)
            store.setHidePreview(7L, hidden = true)

            val restored = SharedPrefsConversationFlagsStore(context).observeFlags().first()
            assertTrue(restored.isAutoReplyOff(7L))
            assertTrue(restored.hidesPreview(7L))
            assertFalse(restored.isAutoReplyOff(8L))
            assertFalse(restored.hidesPreview(8L))

            store.setAutoReply(7L, enabled = true)
            store.setHidePreview(7L, hidden = false)
            val cleared = SharedPrefsConversationFlagsStore(context).observeFlags().first()
            assertFalse(cleared.isAutoReplyOff(7L))
            assertFalse(cleared.hidesPreview(7L))
        }

    @Test
    fun `prune drops every flag of missing threads and keeps existing ones`() =
        runTest {
            val store = SharedPrefsConversationFlagsStore(context)
            store.setPinned(7L, true)
            store.setPinned(8L, true)
            store.setMuted(7L, true)
            store.setSoundUri(7L, "content://media/ringtone/1")
            store.setVibration(7L, false)
            store.setLocked(7L, true)
            store.snoozeUntil(7L, 9_000L)
            store.setAutoReply(7L, false)
            store.setHidePreview(7L, true)

            store.prune(setOf(8L))

            val kept = SharedPrefsConversationFlagsStore(context).observeFlags().first()
            assertTrue(kept.pinnedThreadIds == setOf(8L))
            assertTrue(kept.mutedThreadIds.isEmpty())
            assertTrue(kept.mutedUntilMillis.isEmpty())
            assertTrue(kept.soundUris.isEmpty())
            assertTrue(kept.vibrationOffThreadIds.isEmpty())
            assertTrue(kept.lockedThreadIds.isEmpty())
            assertTrue(kept.snoozedUntilMillis.isEmpty())
            assertTrue(kept.autoReplyOffThreadIds.isEmpty())
            assertTrue(kept.hidePreviewThreadIds.isEmpty())
        }

    @Test
    fun `prune keeps flags of threads waiting in trash`() =
        runTest {
            val store = SharedPrefsConversationFlagsStore(context)
            store.setPinned(7L, true)
            store.setLocked(7L, true)

            store.prune(setOf(7L))

            assertTrue(store.observeFlags().first().isPinned(7L))
            assertTrue(store.observeFlags().first().isLocked(7L))
        }
}
