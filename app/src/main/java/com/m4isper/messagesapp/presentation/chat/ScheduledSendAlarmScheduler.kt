package com.m4isper.messagesapp.presentation.chat

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Ставит и снимает будильник отложенного SMS (без точных разрешений: setAndAllowWhileIdle). */
@Inject
@SingleIn(AppScope::class)
class ScheduledSendAlarmScheduler(
    private val context: Context,
) {
    fun schedule(message: ScheduledMessage) = scheduleAt(message, message.sendAtMillis)

    /** Повтор после временного отказа (нет сети/SIM): сообщение остаётся в списке и ждёт. */
    fun scheduleRetry(message: ScheduledMessage) = scheduleAt(message, System.currentTimeMillis() + RETRY_DELAY_MS)

    fun scheduleAt(
        message: ScheduledMessage,
        triggerAtMillis: Long,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        alarm.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent(message, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
        )
    }

    fun cancel(id: String) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent =
            Intent(context, ScheduledSendReceiver::class.java).apply {
                action = ScheduledSendReceiver.ACTION_SEND_SCHEDULED
                putExtra(ScheduledSendReceiver.EXTRA_ID, id)
            }
        val pending =
            PendingIntent.getBroadcast(
                context,
                id.hashCode(),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
        alarm.cancel(pending)
    }

    private fun pendingIntent(
        message: ScheduledMessage,
        flags: Int,
    ): PendingIntent {
        val intent =
            Intent(context, ScheduledSendReceiver::class.java).apply {
                action = ScheduledSendReceiver.ACTION_SEND_SCHEDULED
                putExtra(ScheduledSendReceiver.EXTRA_ID, message.id)
                putExtra(ScheduledSendReceiver.EXTRA_ADDRESS, message.address)
                putExtra(ScheduledSendReceiver.EXTRA_BODY, message.body)
                putExtra(ScheduledSendReceiver.EXTRA_SEND_AT, message.sendAtMillis)
                message.subscriptionId?.let { putExtra(ScheduledSendReceiver.EXTRA_SUBSCRIPTION_ID, it) }
                message.threadId?.let { putExtra(ScheduledSendReceiver.EXTRA_THREAD_ID, it) }
                putExtra(ScheduledSendReceiver.EXTRA_REPEAT, message.repeat.name)
                if (message.repeatDays.isNotEmpty()) {
                    putExtra(
                        ScheduledSendReceiver.EXTRA_REPEAT_DAYS,
                        message.repeatDays.joinToString(separator = ",") { day -> day.name },
                    )
                }
                if (message.subject.isNotBlank()) {
                    putExtra(ScheduledSendReceiver.EXTRA_SUBJECT, message.subject)
                }
                if (message.attachments.isNotEmpty()) {
                    putStringArrayListExtra(
                        ScheduledSendReceiver.EXTRA_ATTACHMENTS,
                        ScheduledMmsExtras.encode(message.attachments),
                    )
                }
            }
        return PendingIntent.getBroadcast(context, message.id.hashCode(), intent, flags)
    }

    companion object {
        /** Пауза перед повтором отклонённой отправки. */
        const val RETRY_DELAY_MS = 60_000L
    }
}
