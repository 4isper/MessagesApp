package com.m4isper.messagesapp.presentation.chat

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.notifications.withContactAvatar
import com.m4isper.messagesapp.presentation.common.permissions.hasPermission
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.incoming.isQuietForThread
import com.m4isper.messagesapp.presentation.settings.withAppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Показывает напоминание ответить на сообщение; уважает выключенные уведомления и тихие часы. */
class ReplyReminderReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught") // Приёмник не должен ронять процесс из-за фоновой ошибки.
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication
        val threadId = intent.getLongExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, -1L).takeIf { it > 0 }
        if (intent.action != ReplyReminderScheduler.ACTION_REPLY_REMINDER ||
            application == null ||
            threadId == null
        ) {
            return
        }
        val address = intent.getStringExtra(IncomingSmsNotifier.EXTRA_ADDRESS).orEmpty()
        val title = intent.getStringExtra(IncomingSmsNotifier.EXTRA_TITLE).orEmpty()
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val graph = application.appGraph
                val settings = graph.observeSettings().first()
                if (settings.notificationsEnabled) {
                    val flags = graph.observeConversationFlags().first()
                    notify(
                        application,
                        threadId,
                        address,
                        title,
                        muted = graph.isQuietForThread(threadId, settings, flags),
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Reply reminder failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    @Suppress("LongMethod") // Осознанно: единая сборка напоминания — текст, действие «Ответить» и аватар.
    private fun notify(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
        muted: Boolean,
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
        val displayTitle = title.ifBlank { address }.displayLabel()
        val tapIntent =
            Intent(ui, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, threadId)
                putExtra(IncomingSmsNotifier.EXTRA_ADDRESS, address)
                putExtra(IncomingSmsNotifier.EXTRA_TITLE, title)
            }
        val contentIntent =
            PendingIntent.getActivity(
                ui,
                threadId.toInt() + NOTIFICATION_OFFSET,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(ui, channelId)
                .setSmallIcon(R.drawable.ic_stat_message)
                .setColor(ContextCompat.getColor(ui, R.color.brand_teal))
                .setContentTitle(ui.getString(R.string.reply_reminder_title))
                .setContentText(ui.getString(R.string.reply_reminder_text, displayTitle))
                .setContentIntent(contentIntent)
                .addAction(IncomingSmsNotifier.replyAction(ui, threadId, address, fromReminder = true))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(if (muted) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_DEFAULT)
                .withContactAvatar(ui, address, displayTitle)
                .build()
        manager.notify(threadId.toInt() + NOTIFICATION_OFFSET, notification)
    }

    companion object {
        private const val TAG = "ReplyReminder"
        private const val NOTIFICATION_OFFSET = 600_000

        /** Убирает уведомление напоминания после быстрого ответа из него. */
        internal fun cancelNotification(
            context: Context,
            threadId: Long,
        ) {
            context.getSystemService(NotificationManager::class.java)?.cancel(threadId.toInt() + NOTIFICATION_OFFSET)
        }
    }
}
