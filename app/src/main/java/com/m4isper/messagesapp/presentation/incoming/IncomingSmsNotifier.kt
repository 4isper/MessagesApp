package com.m4isper.messagesapp.presentation.incoming

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.common.permissions.hasPermission

/** Уведомления о входящих SMS: один канал, один тап — сразу в диалог. */
object IncomingSmsNotifier {
    const val CHANNEL_ID = "messages"
    const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.THREAD_ID"
    const val EXTRA_ADDRESS = "com.m4isper.messagesapp.extra.ADDRESS"
    const val EXTRA_TITLE = "com.m4isper.messagesapp.extra.TITLE"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_messages),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_description)
            }
        manager.createNotificationChannel(channel)
    }

    fun notifyIncoming(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
        body: String,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannel(context)
        val tapIntent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_THREAD_ID, threadId)
                putExtra(EXTRA_ADDRESS, address)
                putExtra(EXTRA_TITLE, title)
            }
        val contentIntent =
            PendingIntent.getActivity(
                context,
                threadId.toInt(),
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_message)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
        manager.notify(threadId.toInt(), notification)
    }

    fun cancel(
        context: Context,
        threadId: Long,
    ) {
        context.getSystemService(NotificationManager::class.java)?.cancel(threadId.toInt())
    }
}
