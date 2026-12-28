package com.m4isper.messagesapp.presentation.backup

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.AutoBackupState
import com.m4isper.messagesapp.domain.model.autoBackupStatus
import com.m4isper.messagesapp.presentation.common.permissions.hasPermission
import com.m4isper.messagesapp.presentation.intent.ACTION_SHOW_STORAGE
import com.m4isper.messagesapp.presentation.settings.withAppLanguage

/** Локальное напоминание, когда автобэкап просрочен или последняя попытка не удалась. */
object AutoBackupNotifier {
    const val CHANNEL_ID = "backup_reminder"
    private const val NOTIFICATION_ID = 900_001
    private const val REQUEST_CODE = 900_002
    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    /** Приводит уведомление к текущему статусу: показывает для FAILED/OVERDUE, иначе убирает. */
    fun sync(
        context: Context,
        settings: AppSettings,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        if (!settings.notificationsEnabled) {
            cancel(context)
            return
        }
        val ui = context.withAppLanguage()
        val status = autoBackupStatus(settings, nowMillis)
        when (status.state) {
            AutoBackupState.FAILED ->
                show(context, ui.getString(R.string.notification_backup_failed_text))
            AutoBackupState.OVERDUE -> {
                val days = ((nowMillis - status.lastSuccessAtMillis) / MILLIS_PER_DAY).coerceAtLeast(1L).toInt()
                show(context, ui.getString(R.string.notification_backup_overdue_text, days))
            }
            else -> cancel(context)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    private fun show(
        context: Context,
        text: String,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return
        }
        val ui = context.withAppLanguage()
        val manager = ui.getSystemService(NotificationManager::class.java) ?: return
        ensureChannel(ui, manager)
        val contentIntent =
            PendingIntent.getActivity(
                ui,
                REQUEST_CODE,
                Intent(ui, MainActivity::class.java).apply {
                    action = ACTION_SHOW_STORAGE
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(ui, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_backup)
                .setColor(ContextCompat.getColor(ui, R.color.brand_teal))
                .setContentTitle(ui.getString(R.string.notification_backup_title))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun ensureChannel(
        ui: Context,
        manager: NotificationManager,
    ) {
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                ui.getString(R.string.notification_channel_backup),
                NotificationManager.IMPORTANCE_LOW,
            )
        manager.createNotificationChannel(channel)
    }
}
