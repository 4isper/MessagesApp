package com.m4isper.messagesapp.presentation.incoming

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.m4isper.messagesapp.domain.model.AutoRetry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Ставит и снимает будильник автоповтора неудачной отправки (setAndAllowWhileIdle). */
@Inject
@SingleIn(AppScope::class)
class AutoRetryAlarmScheduler(
    private val context: Context,
) {
    fun schedule(
        threadId: Long,
        messageId: Long,
        isMms: Boolean,
        delayMillis: Long,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent =
            baseIntent(messageId, isMms).apply {
                putExtra(AutoRetryReceiver.EXTRA_THREAD_ID, threadId)
                putExtra(AutoRetryReceiver.EXTRA_MESSAGE_ID, messageId)
                putExtra(AutoRetryReceiver.EXTRA_IS_MMS, isMms)
            }
        val pending =
            PendingIntent.getBroadcast(
                context,
                requestCode(messageId, isMms),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        alarm.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + delayMillis,
            pending,
        )
    }

    fun cancel(
        messageId: Long,
        isMms: Boolean,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pending =
            PendingIntent.getBroadcast(
                context,
                requestCode(messageId, isMms),
                baseIntent(messageId, isMms),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
        alarm.cancel(pending)
    }

    private fun baseIntent(
        messageId: Long,
        isMms: Boolean,
    ): Intent =
        Intent(context, AutoRetryReceiver::class.java).apply {
            action = AutoRetryReceiver.ACTION_AUTO_RETRY
            data = Uri.parse("autoretry://${AutoRetry.messageKey(messageId, isMms)}")
        }

    private fun requestCode(
        messageId: Long,
        isMms: Boolean,
    ): Int = AutoRetry.messageKey(messageId, isMms).hashCode()
}
