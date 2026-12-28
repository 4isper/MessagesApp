package com.m4isper.messagesapp.presentation.snooze

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Будильник отложенного чата: без точных разрешений, срабатывает через setAndAllowWhileIdle. */
@Inject
@SingleIn(AppScope::class)
class SnoozeAlarmScheduler(
    private val context: Context,
) {
    fun schedule(
        threadId: Long,
        untilMillis: Long,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        alarm.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            untilMillis,
            pendingIntent(threadId, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
        )
    }

    fun cancel(threadId: Long) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pending =
            PendingIntent.getBroadcast(
                context,
                requestCode(threadId),
                intent(threadId),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
        alarm.cancel(pending)
    }

    private fun pendingIntent(
        threadId: Long,
        flags: Int,
    ): PendingIntent = PendingIntent.getBroadcast(context, requestCode(threadId), intent(threadId), flags)

    private fun intent(threadId: Long): Intent =
        Intent(context, SnoozeExpiryReceiver::class.java).apply {
            action = ACTION_SNOOZE_EXPIRED
            putExtra(EXTRA_THREAD_ID, threadId)
        }

    private fun requestCode(threadId: Long): Int = (threadId xor (threadId ushr REQUEST_CODE_SHIFT)).toInt()

    companion object {
        const val ACTION_SNOOZE_EXPIRED = "com.m4isper.messagesapp.action.SNOOZE_EXPIRED"
        const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.SNOOZE_THREAD_ID"
        private const val REQUEST_CODE_SHIFT = 32
    }
}
