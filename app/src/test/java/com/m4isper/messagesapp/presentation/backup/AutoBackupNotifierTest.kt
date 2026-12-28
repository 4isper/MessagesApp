package com.m4isper.messagesapp.presentation.backup

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import com.m4isper.messagesapp.domain.model.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AutoBackupNotifierTest {
    private val context = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val now = 1_800_000_000_000L
    private val day = 24L * 60L * 60L * 1000L

    private fun settings(
        lastSuccessMillis: Long = now - 5 * day,
        lastFailedMillis: Long = 0L,
        notificationsEnabled: Boolean = true,
    ) = AppSettings(
        autoBackupIntervalDays = 1,
        autoBackupFolderUri = "content://tree/backup",
        autoBackupLastAtMillis = lastSuccessMillis,
        autoBackupLastFailedAtMillis = lastFailedMillis,
        notificationsEnabled = notificationsEnabled,
    )

    @Test
    fun `overdue backup posts a reminder with the number of days`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        AutoBackupNotifier.sync(context, settings(), now)

        val notification = shadowOf(manager).allNotifications.single()
        assertEquals("Backup is out of date", notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertTrue(
            notification.extras
                .getCharSequence(Notification.EXTRA_TEXT)
                .toString()
                .contains("5 days"),
        )
        assertNotNull(manager.getNotificationChannel(AutoBackupNotifier.CHANNEL_ID))
    }

    @Test
    fun `failed backup posts a failure reminder`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        AutoBackupNotifier.sync(
            context,
            settings(lastSuccessMillis = now - 10 * day, lastFailedMillis = now - 1_000L),
            now,
        )

        val text =
            shadowOf(
                manager,
            ).allNotifications.single().extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertTrue(text.contains("last backup attempt failed"))
    }

    @Test
    fun `fresh backup success cancels the reminder`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        AutoBackupNotifier.sync(context, settings(), now)
        assertTrue(shadowOf(manager).allNotifications.isNotEmpty())

        AutoBackupNotifier.sync(context, settings(lastSuccessMillis = now - 60_000L), now)

        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }

    @Test
    fun `disabled notifications or disabled backup remove the reminder`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        AutoBackupNotifier.sync(context, settings(), now)
        AutoBackupNotifier.sync(context, settings(notificationsEnabled = false), now)
        assertTrue(shadowOf(manager).allNotifications.isEmpty())

        AutoBackupNotifier.sync(context, settings(), now)
        AutoBackupAlarmScheduler.schedule(context, 0)
        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }

    @Test
    fun `never backed up settings do not show a reminder`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        AutoBackupNotifier.sync(context, settings(lastSuccessMillis = 0L), now)

        assertTrue(shadowOf(manager).allNotifications.isEmpty())
        assertNull(manager.getNotificationChannel(AutoBackupNotifier.CHANNEL_ID))
    }
}
