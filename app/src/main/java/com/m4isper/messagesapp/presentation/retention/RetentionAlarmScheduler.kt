package com.m4isper.messagesapp.presentation.retention

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Ставит ежедневный будильник очистки по сроку хранения (без точных разрешений). */
object RetentionAlarmScheduler {
    fun schedule(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent =
            Intent(context, RetentionReceiver::class.java).apply {
                action = RetentionReceiver.ACTION_CLEAN
            }
        val pending =
            PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        alarm.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + INTERVAL_MILLIS,
            pending,
        )
    }

    const val INTERVAL_MILLIS: Long = 24L * 60L * 60L * 1000L
    private const val REQUEST_CODE = 41_001
}
