package com.m4isper.messagesapp.presentation.chat

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier

/** Ставит и снимает будильник напоминания ответить (без точных разрешений). */
object ReplyReminderScheduler {
    private const val REQUEST_OFFSET = 400_000

    fun schedule(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
        triggerAtMillis: Long,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        alarm.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent(
                context,
                threadId,
                address,
                title,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
    }

    fun cancel(
        context: Context,
        threadId: Long,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pending =
            PendingIntent.getBroadcast(
                context,
                requestCode(threadId),
                intent(context, threadId, "", ""),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
        alarm.cancel(pending)
    }

    private fun pendingIntent(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
        flags: Int,
    ): PendingIntent =
        PendingIntent.getBroadcast(context, requestCode(threadId), intent(context, threadId, address, title), flags)

    private fun intent(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
    ): Intent =
        Intent(context, ReplyReminderReceiver::class.java).apply {
            action = ACTION_REPLY_REMINDER
            putExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, threadId)
            putExtra(IncomingSmsNotifier.EXTRA_ADDRESS, address)
            putExtra(IncomingSmsNotifier.EXTRA_TITLE, title)
        }

    private fun requestCode(threadId: Long): Int = threadId.toInt() + REQUEST_OFFSET

    const val ACTION_REPLY_REMINDER = "com.m4isper.messagesapp.action.REPLY_REMINDER"
}
