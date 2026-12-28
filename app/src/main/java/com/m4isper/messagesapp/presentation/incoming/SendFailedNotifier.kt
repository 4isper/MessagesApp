package com.m4isper.messagesapp.presentation.incoming

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.notifications.withContactAvatar
import com.m4isper.messagesapp.presentation.common.permissions.hasPermission
import com.m4isper.messagesapp.presentation.settings.withAppLanguage

/**
 * Уведомление «Сообщение не отправлено» с кнопкой Retry — для случаев, когда чат
 * закрыт и пользователь не видит failed-пузырь. Открытый чат уже показывает
 * ошибку пузырём и снекбаром, там уведомление не нужно.
 */
object SendFailedNotifier {
    private const val NOTIFICATION_OFFSET = 500_000

    fun notifyFailed(
        context: Context,
        threadId: Long,
        messageId: Long,
        address: String,
        title: String,
        body: String,
        hideContent: Boolean = false,
        isMms: Boolean = false,
        muted: Boolean = false,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return
        }
        val ui = context.withAppLanguage()
        val manager = ui.getSystemService(NotificationManager::class.java) ?: return
        IncomingSmsNotifier.ensureChannel(ui)
        val channelId = if (muted) IncomingSmsNotifier.CHANNEL_ID_MUTED else IncomingSmsNotifier.CHANNEL_ID
        val notification =
            NotificationCompat
                .Builder(ui, channelId)
                .setSmallIcon(R.drawable.ic_stat_message)
                .setColor(ContextCompat.getColor(ui, R.color.brand_teal))
                .setContentTitle(ui.getString(R.string.notification_send_failed_title))
                .setContentText(
                    if (hideContent) {
                        ui.getString(R.string.notification_hidden_text)
                    } else {
                        ui.getString(R.string.notification_send_failed_text, title.displayLabel(), body)
                    },
                ).setContentIntent(contentIntent(ui, threadId, address, title))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_ERROR)
                .apply { if (!hideContent) withContactAvatar(ui, address, title) }
                .addAction(retryAction(ui, threadId, messageId, address, isMms))
                .build()
        manager.notify(threadId.toInt() + NOTIFICATION_OFFSET, notification)
    }

    private fun contentIntent(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
    ): PendingIntent =
        PendingIntent.getActivity(
            context,
            threadId.toInt() + NOTIFICATION_OFFSET,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, threadId)
                putExtra(IncomingSmsNotifier.EXTRA_ADDRESS, address)
                putExtra(IncomingSmsNotifier.EXTRA_TITLE, title)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun retryAction(
        context: Context,
        threadId: Long,
        messageId: Long,
        address: String,
        isMms: Boolean,
    ): NotificationCompat.Action {
        val intent =
            Intent(context, SmsNotificationActionReceiver::class.java).apply {
                action = SmsNotificationActionReceiver.ACTION_RETRY
                putExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, threadId)
                putExtra(SmsNotificationActionReceiver.EXTRA_MESSAGE_ID, messageId)
                putExtra(IncomingSmsNotifier.EXTRA_ADDRESS, address)
                putExtra(SmsNotificationActionReceiver.EXTRA_IS_MMS, isMms)
            }
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                threadId.toInt() + NOTIFICATION_OFFSET + 1,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Action
            .Builder(R.drawable.ic_refresh, context.getString(R.string.retry), pendingIntent)
            .build()
    }

    fun cancel(
        context: Context,
        threadId: Long,
    ) {
        context.getSystemService(NotificationManager::class.java)?.cancel(threadId.toInt() + NOTIFICATION_OFFSET)
    }
}
