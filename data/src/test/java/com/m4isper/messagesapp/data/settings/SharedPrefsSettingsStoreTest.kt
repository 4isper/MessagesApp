package com.m4isper.messagesapp.data.settings

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.QuietHours
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.model.UnreadReminder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsSettingsStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `quiet hours persist and clamp minutes into a day`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            assertFalse(store.observeSettings().first().quietHoursEnabled)
            store.setQuietHoursEnabled(true)
            store.setQuietHoursStart(23 * 60)
            store.setQuietHoursEnd(7 * 60)

            val restored = SharedPrefsSettingsStore(context).observeSettings().first()
            assertTrue(restored.quietHoursEnabled)
            assertEquals(23 * 60, restored.quietHoursStartMinutes)
            assertEquals(7 * 60, restored.quietHoursEndMinutes)

            store.setQuietHoursStart(5000)
            store.setQuietHoursEnd(-5)
            assertEquals(1439, store.observeSettings().first().quietHoursStartMinutes)
            assertEquals(0, store.observeSettings().first().quietHoursEndMinutes)
        }

    @Test
    fun `mms quality persists and unknown value falls back to standard`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            assertEquals(MmsQuality.STANDARD, store.observeSettings().first().mmsQuality)
            store.setMmsQuality(MmsQuality.HIGH)
            assertEquals(MmsQuality.HIGH, SharedPrefsSettingsStore(context).observeSettings().first().mmsQuality)
            context
                .getSharedPreferences("settings", 0)
                .edit()
                .putString("mms_quality", "ULTRA")
                .commit()
            assertEquals(MmsQuality.STANDARD, SharedPrefsSettingsStore(context).observeSettings().first().mmsQuality)
        }

    @Test
    fun `auto reply settings persist and clamp minutes`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            assertFalse(store.observeSettings().first().autoReplyEnabled)
            store.setAutoReplyEnabled(true)
            store.setAutoReplyText("  Занят  ")
            store.setAutoReplyStart(9 * 60)
            store.setAutoReplyEnd(18 * 60)

            val restored = SharedPrefsSettingsStore(context).observeSettings().first()
            assertTrue(restored.autoReplyEnabled)
            assertEquals("Занят", restored.autoReplyText)
            assertEquals(9 * 60, restored.autoReplyStartMinutes)
            assertEquals(18 * 60, restored.autoReplyEndMinutes)

            store.setAutoReplyStart(9999)
            assertEquals(1439, store.observeSettings().first().autoReplyStartMinutes)
        }

    @Test
    fun `defaults match the app without settings`() =
        runBlocking {
            assertEquals(AppSettings(), SharedPrefsSettingsStore(context).observeSettings().first())
        }

    @Test
    fun `theme survives a new store instance`() =
        runBlocking {
            SharedPrefsSettingsStore(context).setThemeMode(ThemeMode.DARK)
            assertEquals(ThemeMode.DARK, SharedPrefsSettingsStore(context).observeSettings().first().themeMode)
        }

    @Test
    fun `amoled black survives a new store instance`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            assertFalse(store.observeSettings().first().amoledBlack)
            store.setAmoledBlack(true)
            assertTrue(SharedPrefsSettingsStore(context).observeSettings().first().amoledBlack)
            store.setAmoledBlack(false)
            assertFalse(SharedPrefsSettingsStore(context).observeSettings().first().amoledBlack)
        }

    @Test
    fun `toggles and default sim are persisted`() =
        runBlocking {
            SharedPrefsSettingsStore(context).apply {
                setDynamicColor(false)
                setNotificationsEnabled(false)
                setDefaultSimId(2)
            }
            val restored = SharedPrefsSettingsStore(context).observeSettings().first()
            assertFalse(restored.dynamicColor)
            assertFalse(restored.notificationsEnabled)
            assertEquals(2, restored.defaultSimId)
        }

    @Test
    fun `observers see updates immediately`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            store.setNotificationsEnabled(false)
            assertFalse(store.observeSettings().first().notificationsEnabled)
        }

    @Test
    fun `null clears the default sim`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            store.setDefaultSimId(1)
            store.setDefaultSimId(null)
            assertNull(SharedPrefsSettingsStore(context).observeSettings().first().defaultSimId)
        }

    @Test
    fun `app language survives a new store instance`() =
        runBlocking {
            SharedPrefsSettingsStore(context).setAppLanguage("de")
            assertEquals("de", SharedPrefsSettingsStore(context).observeSettings().first().appLanguage)
            SharedPrefsSettingsStore(context).setAppLanguage("")
            assertEquals("", SharedPrefsSettingsStore(context).observeSettings().first().appLanguage)
        }

    @Test
    fun `unknown stored theme falls back to system`() =
        runBlocking {
            context
                .getSharedPreferences("settings", 0)
                .edit()
                .putString("theme_mode", "SEPIA")
                .commit()
            assertEquals(ThemeMode.SYSTEM, SharedPrefsSettingsStore(context).observeSettings().first().themeMode)
        }

    @Test
    fun `swipe actions survive a new store instance`() =
        runBlocking {
            SharedPrefsSettingsStore(context).apply {
                setSwipeStartAction(SwipeAction.NONE)
                setSwipeEndAction(SwipeAction.MARK_READ)
            }
            val restored = SharedPrefsSettingsStore(context).observeSettings().first()
            assertEquals(SwipeAction.NONE, restored.swipeStartAction)
            assertEquals(SwipeAction.MARK_READ, restored.swipeEndAction)
        }

    @Test
    fun `unknown stored swipe action falls back to the default`() =
        runBlocking {
            context
                .getSharedPreferences("settings", 0)
                .edit()
                .putString("swipe_start_action", "SOMETHING_UNKNOWN")
                .putString("swipe_end_action", "SMS")
                .commit()
            val restored = SharedPrefsSettingsStore(context).observeSettings().first()
            assertEquals(SwipeAction.DEFAULT_START, restored.swipeStartAction)
            assertEquals(SwipeAction.DEFAULT_END, restored.swipeEndAction)
        }

    @Test
    fun `unread reminder interval survives a new store instance and rejects unknown values`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            assertEquals(UnreadReminder.DEFAULT_MINUTES, store.observeSettings().first().unreadReminderMinutes)

            store.setUnreadReminderMinutes(15)
            assertEquals(15, SharedPrefsSettingsStore(context).observeSettings().first().unreadReminderMinutes)

            store.setUnreadReminderMinutes(7)
            assertEquals(UnreadReminder.DEFAULT_MINUTES, store.observeSettings().first().unreadReminderMinutes)

            store.setUnreadReminderMinutes(0)
            assertEquals(0, SharedPrefsSettingsStore(context).observeSettings().first().unreadReminderMinutes)
        }

    @Test
    fun `chat text size persists and unknown value falls back to normal`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            assertEquals(ChatTextSize.NORMAL, store.observeSettings().first().chatTextSize)

            store.setChatTextSize(ChatTextSize.LARGE)
            assertEquals(ChatTextSize.LARGE, SharedPrefsSettingsStore(context).observeSettings().first().chatTextSize)

            context
                .getSharedPreferences("settings", 0)
                .edit()
                .putString("chat_text_size", "HUGE")
                .commit()
            assertEquals(ChatTextSize.NORMAL, SharedPrefsSettingsStore(context).observeSettings().first().chatTextSize)
        }

    @Test
    fun `auto backup settings persist and unknown interval falls back to off`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            val defaults = store.observeSettings().first()
            assertEquals(0, defaults.autoBackupIntervalDays)
            assertEquals("", defaults.autoBackupFolderUri)
            assertEquals(0L, defaults.autoBackupLastAtMillis)

            store.setAutoBackupIntervalDays(7)
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            store.setAutoBackupLastAtMillis(1_700_000_000_000L)
            store.setAutoBackupPassword("секрет")
            store.setAutoBackupLastFailedAtMillis(1_700_000_100_000L)
            store.setAutoBackupLastBytes(4096L)
            val restored = SharedPrefsSettingsStore(context).observeSettings().first()
            assertEquals(7, restored.autoBackupIntervalDays)
            assertEquals("content://docs/tree/primary%3ADownload", restored.autoBackupFolderUri)
            assertEquals(1_700_000_000_000L, restored.autoBackupLastAtMillis)
            assertEquals("секрет", restored.autoBackupPassword)
            assertEquals(1_700_000_100_000L, restored.autoBackupLastFailedAtMillis)
            assertEquals(4096L, restored.autoBackupLastBytes)

            store.setAutoBackupLastFailedAtMillis(-1L)
            store.setAutoBackupLastBytes(-5L)
            assertEquals(0L, store.observeSettings().first().autoBackupLastFailedAtMillis)
            assertEquals(0L, store.observeSettings().first().autoBackupLastBytes)

            store.setAutoBackupIntervalDays(3)
            assertEquals(0, SharedPrefsSettingsStore(context).observeSettings().first().autoBackupIntervalDays)
        }

    @Test
    fun `message signature persists and is trimmed`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            val defaults = store.observeSettings().first()
            assertFalse(defaults.signatureEnabled)
            assertEquals("", defaults.signatureText)

            store.setSignatureEnabled(true)
            store.setSignatureText("  — Иван  ")

            val restored = SharedPrefsSettingsStore(context).observeSettings().first()
            assertTrue(restored.signatureEnabled)
            assertEquals("— Иван", restored.signatureText)

            store.setSignatureEnabled(false)
            assertFalse(SharedPrefsSettingsStore(context).observeSettings().first().signatureEnabled)
            assertEquals("— Иван", SharedPrefsSettingsStore(context).observeSettings().first().signatureText)
        }

    @Test
    fun `per-sim notification sound and vibration persist`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            assertTrue(
                store
                    .observeSettings()
                    .first()
                    .simSoundUris
                    .isEmpty(),
            )
            assertTrue(
                store
                    .observeSettings()
                    .first()
                    .simVibrationOff
                    .isEmpty(),
            )

            store.setSimSoundUri(1, "  content://sound/sim1  ")
            store.setSimSoundUri(2, "content://sound/sim2")
            store.setSimVibration(2, enabled = false)

            val restored = SharedPrefsSettingsStore(context).observeSettings().first()
            assertEquals(mapOf(1 to "content://sound/sim1", 2 to "content://sound/sim2"), restored.simSoundUris)
            assertEquals(setOf(2), restored.simVibrationOff)

            store.setSimSoundUri(1, null)
            store.setSimVibration(2, enabled = true)
            val cleared = SharedPrefsSettingsStore(context).observeSettings().first()
            assertEquals(mapOf(2 to "content://sound/sim2"), cleared.simSoundUris)
            assertTrue(cleared.simVibrationOff.isEmpty())
        }

    @Test
    fun `quiet hours weekend, important skip and contacts-only auto-reply persist`() =
        runBlocking {
            val store = SharedPrefsSettingsStore(context)
            val defaults = store.observeSettings().first()
            assertFalse(defaults.quietHoursWeekendEnabled)
            assertEquals(QuietHours.DEFAULT_WEEKEND_START_MINUTES, defaults.quietHoursWeekendStartMinutes)
            assertEquals(QuietHours.DEFAULT_WEEKEND_END_MINUTES, defaults.quietHoursWeekendEndMinutes)
            assertFalse(defaults.quietHoursSkipImportant)
            assertFalse(defaults.autoReplyContactsOnly)

            store.setQuietHoursWeekendEnabled(true)
            store.setQuietHoursWeekendStart(23 * 60 + 30)
            store.setQuietHoursWeekendEnd(9 * 60)
            store.setQuietHoursSkipImportant(true)
            store.setAutoReplyContactsOnly(true)

            val restored = SharedPrefsSettingsStore(context).observeSettings().first()
            assertTrue(restored.quietHoursWeekendEnabled)
            assertEquals(23 * 60 + 30, restored.quietHoursWeekendStartMinutes)
            assertEquals(9 * 60, restored.quietHoursWeekendEndMinutes)
            assertTrue(restored.quietHoursSkipImportant)
            assertTrue(restored.autoReplyContactsOnly)

            store.setQuietHoursWeekendStart(5000)
            store.setQuietHoursWeekendEnd(-5)
            val clamped = SharedPrefsSettingsStore(context).observeSettings().first()
            assertEquals(QuietHours.MINUTES_PER_DAY - 1, clamped.quietHoursWeekendStartMinutes)
            assertEquals(0, clamped.quietHoursWeekendEndMinutes)
        }
}
