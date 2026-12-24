package com.m4isper.messagesapp.presentation.backup

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Ставит и снимает будильник автобэкапа (без точных разрешений: setAndAllowWhileIdle). */
object AutoBackupAlarmScheduler {
    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    private const val REQUEST_CODE = 41_002

    /** Интервал 0 или меньше — автобэкап выключен, будильник снимается. */
    fun schedule(
        context: Context,
        intervalDays: Int,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context)
        if (intervalDays <= 0) {
            alarm.cancel(pending)
            AutoBackupNotifier.cancel(context)
            return
        }
        alarm.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + intervalDays * DAY_MILLIS,
            pending,
        )
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent =
            Intent(context, AutoBackupReceiver::class.java).apply {
                action = AutoBackupReceiver.ACTION_BACKUP
            }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
