package com.m4isper.messagesapp.presentation.incoming

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.presentation.common.permissions.hasPermission

/**
 * Уведомления о входящих SMS: MessagingStyle с историей переписки, быстрый ответ
 * и «Прочитано» прямо из шторки, тап — сразу в диалог.
 */
object IncomingSmsNotifier {
    const val CHANNEL_ID = "messages"
    const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.THREAD_ID"
    const val EXTRA_ADDRESS = "com.m4isper.messagesapp.extra.ADDRESS"
    const val EXTRA_TITLE = "com.m4isper.messagesapp.extra.TITLE"
    const val EXTRA_CONTACT_ID = "com.m4isper.messagesapp.extra.CONTACT_ID"
    const val KEY_REPLY_TEXT = "com.m4isper.messagesapp.extra.REPLY_TEXT"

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
        contactId: Long?,
        title: String,
        history: List<Message>,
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
                if (contactId != null) putExtra(EXTRA_CONTACT_ID, contactId)
            }
        val contentIntent =
            PendingIntent.getActivity(
                context,
                threadId.toInt(),
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val previewText = history.lastOrNull { !it.isOutgoing }?.let { previewOf(context, it) }.orEmpty()
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_message)
                .setContentTitle(title)
                .setContentText(previewText)
                .setStyle(messagingStyle(context, title, address, history))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .addAction(replyAction(context, threadId, address))
                .addAction(markReadAction(context, threadId))
                .build()
        manager.notify(threadId.toInt(), notification)
    }

    fun cancel(
        context: Context,
        threadId: Long,
    ) {
        context.getSystemService(NotificationManager::class.java)?.cancel(threadId.toInt())
    }

    /** Уведомления выключены в настройках приложения: убираем уже показанные. */
    fun cancelAll(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancelAll()
    }

    private fun messagingStyle(
        context: Context,
        title: String,
        address: String,
        history: List<Message>,
    ): NotificationCompat.MessagingStyle {
        val user =
            Person
                .Builder()
                .setName(context.getString(R.string.notification_you))
                .setImportant(true)
                .build()
        val style = NotificationCompat.MessagingStyle(user)
        val sender =
            Person
                .Builder()
                .setName(title)
                .setKey(address)
                .setImportant(true)
                .build()
        history.takeLast(HISTORY_LIMIT).forEach { message ->
            val text = previewOf(context, message)
            if (message.isOutgoing) {
                style.addMessage(text, message.timestampMillis, user)
            } else {
                style.addMessage(text, message.timestampMillis, sender)
            }
        }
        return style
    }

    private fun previewOf(
        context: Context,
        message: Message,
    ): String =
        if (message.isMms && message.body.isBlank()) {
            context.getString(R.string.chat_mms_placeholder)
        } else {
            message.body
        }

    private fun replyAction(
        context: Context,
        threadId: Long,
        address: String,
    ): NotificationCompat.Action {
        val replyIntent =
            Intent(context, SmsNotificationActionReceiver::class.java).apply {
                action = SmsNotificationActionReceiver.ACTION_REPLY
                putExtra(EXTRA_THREAD_ID, threadId)
                putExtra(EXTRA_ADDRESS, address)
            }
        // RemoteInput заполняет система, поэтому PendingIntent должен быть изменяемым.
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                threadId.toInt(),
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
        val remoteInput =
            RemoteInput
                .Builder(KEY_REPLY_TEXT)
                .setLabel(context.getString(R.string.notification_reply_label))
                .build()
        return NotificationCompat.Action
            .Builder(
                R.drawable.ic_reply,
                context.getString(R.string.notification_action_reply),
                pendingIntent,
            ).addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()
    }

    private fun markReadAction(
        context: Context,
        threadId: Long,
    ): NotificationCompat.Action {
        val intent =
            Intent(context, SmsNotificationActionReceiver::class.java).apply {
                action = SmsNotificationActionReceiver.ACTION_MARK_READ
                putExtra(EXTRA_THREAD_ID, threadId)
            }
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                threadId.toInt() + MARK_READ_REQUEST_OFFSET,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Action
            .Builder(
                R.drawable.ic_done_all,
                context.getString(R.string.notification_action_mark_read),
                pendingIntent,
            ).build()
    }

    private const val HISTORY_LIMIT = 6
    private const val MARK_READ_REQUEST_OFFSET = 100_000
}
