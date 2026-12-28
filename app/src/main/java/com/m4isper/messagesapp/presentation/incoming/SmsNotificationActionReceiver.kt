package com.m4isper.messagesapp.presentation.incoming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.RemoteInput
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.model.notificationToneFor
import com.m4isper.messagesapp.presentation.chat.ReplyReminderReceiver
import com.m4isper.messagesapp.presentation.widget.refreshWidgetsAndShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Действия из уведомления о входящем SMS: быстрый ответ (RemoteInput) уходит
 * через тот же SendMessageUseCase, что и из чата, «Прочитано» просто закрывает
 * уведомление и помечает ветку.
 */
class SmsNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication
        val threadId = intent.getLongExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, -1L).takeIf { it > 0 }
        val action = intent.action
        val fromReminder = intent.getBooleanExtra(EXTRA_FROM_REMINDER, false)
        val messageId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L).takeIf { it > 0 }
        val isMms = intent.getBooleanExtra(EXTRA_IS_MMS, false)
        val replyText =
            RemoteInput
                .getResultsFromIntent(intent)
                ?.getCharSequence(IncomingSmsNotifier.KEY_REPLY_TEXT)
                ?.toString()
                ?.trim()
                .orEmpty()
        if (application != null && threadId != null) {
            val isReply = action == ACTION_REPLY && replyText.isNotEmpty()
            val isRetry = action == ACTION_RETRY && messageId != null
            val handledWithoutText =
                action == ACTION_MARK_READ || action == ACTION_BLOCK || action == ACTION_SNOOZE_REMINDER
            if (handledWithoutText || isReply || isRetry) {
                startWork(
                    application = application,
                    threadId = threadId,
                    action = if (isRetry) ACTION_RETRY else action,
                    address = intent.getStringExtra(IncomingSmsNotifier.EXTRA_ADDRESS).orEmpty(),
                    replyText = replyText,
                    messageId = messageId,
                    isMms = isMms,
                    fromReminder = fromReminder,
                )
            }
        }
    }

    // Действие из уведомления не должно ронять процесс: любая ошибка логируется,
    // а система получает finish() в finally.
    @Suppress("TooGenericExceptionCaught")
    private fun startWork(
        application: MessagesApplication,
        threadId: Long,
        action: String?,
        address: String,
        replyText: String,
        messageId: Long?,
        isMms: Boolean,
        fromReminder: Boolean,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            var workDone = false
            try {
                val graph = application.appGraph
                if (action == ACTION_RETRY) {
                    retryFailed(application, threadId, messageId, isMms)
                } else if (action == ACTION_REPLY) {
                    when (val result = graph.sendMessage(threadId, address, replyText)) {
                        is SendMessageResult.Queued -> {
                            // Закрываем broadcast сразу, чтобы SystemUI начал завершать спиннер.
                            pendingResult.finish()
                            workDone = true
                            finishQuickReply(application, threadId, address, fromReminder)
                        }
                        is SendMessageResult.Rejected -> Log.w(TAG, "Quick reply rejected: ${result.reason}")
                    }
                } else if (action == ACTION_SNOOZE_REMINDER) {
                    snoozeReminder(application, threadId, address)
                } else if (action == ACTION_BLOCK) {
                    if (address.isNotBlank()) graph.blockAddress(address)
                    refreshWidgetsAndShortcuts(application)
                    IncomingSmsNotifier.cancel(application, threadId)
                } else {
                    graph.markConversationRead(threadId)
                    refreshWidgetsAndShortcuts(application)
                    IncomingSmsNotifier.cancel(application, threadId)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Notification action failed", e)
            } finally {
                if (!workDone) pendingResult.finish()
            }
        }
    }

    /** «Напомнить позже»: убирает текущее уведомление и будит о непрочитанном через час. */
    private suspend fun snoozeReminder(
        application: MessagesApplication,
        threadId: Long,
        address: String,
    ) {
        val participant = application.appGraph.contactsLookup.lookup(address)
        IncomingSmsNotifier.cancel(application, threadId)
        UnreadReminderScheduler.schedule(
            context = application,
            threadId = threadId,
            address = address,
            title = participant.label,
            contactId = participant.contactId,
            delayMillis = REMIND_LATER_DELAY_MS,
        )
    }

    private suspend fun finishQuickReply(
        application: MessagesApplication,
        threadId: Long,
        address: String,
        fromReminder: Boolean,
    ) {
        application.appGraph.markConversationRead(threadId)
        refreshWidgetsAndShortcuts(application)
        if (fromReminder) {
            ReplyReminderReceiver.cancelNotification(application, threadId)
        } else {
            // Пока висит спиннер, SystemUI игнорирует cancel: сначала обновляем уведомление
            // историей с нашим ответом, затем закрываем.
            updateNotification(application, threadId, address)
            delay(QUICK_REPLY_DISMISS_DELAY_MS)
            IncomingSmsNotifier.cancel(application, threadId)
        }
    }

    private suspend fun retryFailed(
        application: MessagesApplication,
        threadId: Long,
        messageId: Long?,
        isMms: Boolean,
    ) {
        val graph = application.appGraph
        val failed =
            messageId?.let { id ->
                graph
                    .observeMessages(threadId)
                    .first()
                    .firstOrNull { message ->
                        message.id == id && message.isOutgoing && message.isMms == isMms
                    }
            } ?: return
        when (val result = graph.retryMessage(failed)) {
            is SendMessageResult.Queued -> SendFailedNotifier.cancel(application, threadId)
            is SendMessageResult.Rejected -> Log.w(TAG, "Retry rejected: ${result.reason}")
        }
    }

    private suspend fun updateNotification(
        application: MessagesApplication,
        threadId: Long,
        address: String,
    ) {
        val graph = application.appGraph
        val participant = graph.contactsLookup.lookup(address)
        val history =
            runCatching { graph.observeMessages(threadId).first() }
                .getOrElse { error ->
                    Log.w(TAG, "Couldn't refresh notification history", error)
                    emptyList()
                }
        if (history.isNotEmpty()) {
            val flags = graph.observeConversationFlags().first()
            val settings = graph.observeSettings().first()
            val tone =
                notificationToneFor(
                    settings = settings,
                    subscriptionId = history.lastOrNull { message -> !message.isOutgoing }?.subscriptionId,
                    chatSoundUri = flags.soundUri(threadId),
                    chatVibrationOff = flags.isVibrationOff(threadId),
                )
            IncomingSmsNotifier.notifyIncoming(
                context = application,
                threadId = threadId,
                address = address,
                contactId = participant.contactId,
                title = participant.label,
                history = history,
                muted = flags.isMuted(threadId) || graph.isQuietForThread(threadId, settings, flags),
                hideContent =
                    graph.observeSecurity().first().hideNotificationPreviews ||
                        flags.isLocked(threadId) ||
                        flags.hidesPreview(threadId),
                reminderDelayMillis = settings.unreadReminderMinutes.toLong() * MILLIS_PER_MINUTE,
                soundUri = tone.soundUri,
                vibrate = tone.vibrate,
            )
        }
    }

    companion object {
        const val ACTION_REPLY = "com.m4isper.messagesapp.action.REPLY"
        const val ACTION_MARK_READ = "com.m4isper.messagesapp.action.MARK_READ"
        const val ACTION_BLOCK = "com.m4isper.messagesapp.action.BLOCK"
        const val ACTION_RETRY = "com.m4isper.messagesapp.action.RETRY_SEND_FAILED"
        const val ACTION_SNOOZE_REMINDER = "com.m4isper.messagesapp.action.SNOOZE_REMINDER"
        const val EXTRA_MESSAGE_ID = "com.m4isper.messagesapp.extra.MESSAGE_ID"
        const val EXTRA_IS_MMS = "com.m4isper.messagesapp.extra.IS_MMS"
        const val EXTRA_FROM_REMINDER = "com.m4isper.messagesapp.extra.FROM_REMINDER"
        private const val TAG = "SmsNotificationAction"
        private const val QUICK_REPLY_DISMISS_DELAY_MS = 1500L
        private const val REMIND_LATER_DELAY_MS = 60L * 60L * 1000L
        private const val MILLIS_PER_MINUTE = 60_000L
    }
}
