package com.m4isper.messagesapp.presentation.incoming

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Планирует и отменяет повторное напоминание о непрочитанном диалоге. */
object UnreadReminderScheduler {
    private const val REMINDER_REQUEST_OFFSET = 300_000

    /** Насколько позже напомнить о непрочитанном по умолчанию. */
    const val DEFAULT_DELAY_MS = 5 * 60 * 1000L

    fun schedule(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
        contactId: Long?,
        delayMillis: Long = DEFAULT_DELAY_MS,
    ) {
        if (delayMillis <= 0) return
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent =
            Intent(context, UnreadReminderReceiver::class.java).apply {
                putExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, threadId)
                putExtra(IncomingSmsNotifier.EXTRA_ADDRESS, address)
                putExtra(IncomingSmsNotifier.EXTRA_TITLE, title)
                if (contactId != null) putExtra(IncomingSmsNotifier.EXTRA_CONTACT_ID, contactId)
            }
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                threadId.toInt() + REMINDER_REQUEST_OFFSET,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delayMillis, pendingIntent)
    }

    fun cancel(
        context: Context,
        threadId: Long,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                threadId.toInt() + REMINDER_REQUEST_OFFSET,
                Intent(context, UnreadReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
        alarm.cancel(pendingIntent)
    }
}
