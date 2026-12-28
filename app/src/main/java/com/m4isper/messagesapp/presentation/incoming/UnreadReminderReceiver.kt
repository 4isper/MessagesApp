package com.m4isper.messagesapp.presentation.incoming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.NotificationTone
import com.m4isper.messagesapp.domain.model.notificationToneFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Напоминание о непрочитанном: через несколько минут после входящего, если чат
 * так и не открыли и в ветке остались непрочитанные, уведомление обновляется
 * ещё раз (и планирует следующее напоминание). Беззвучные диалоги не будим.
 */
class UnreadReminderReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught") // Фоновое напоминание не должно ронять процесс.
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication ?: return
        val threadId = intent.getLongExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, -1L).takeIf { it > 0 } ?: return
        val address = intent.getStringExtra(IncomingSmsNotifier.EXTRA_ADDRESS).orEmpty()
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                remind(application, threadId, address)
            } catch (e: Exception) {
                Log.e(TAG, "Unread reminder failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun remind(
        application: MessagesApplication,
        threadId: Long,
        address: String,
    ) {
        val graph = application.appGraph
        val settings = graph.observeSettings().first()
        val flags = graph.observeConversationFlags().first()
        val reminderMinutes = settings.unreadReminderMinutes
        val windowOpen =
            VisibleChat.threadId != threadId &&
                settings.notificationsEnabled &&
                reminderMinutes > 0 &&
                !graph.isQuietForThread(threadId, settings, flags)
        if (windowOpen) {
            val history = graph.observeMessages(threadId).first()
            val hasUnread = history.any { message -> !message.isOutgoing && !message.isRead }
            val allowed = !flags.isMuted(threadId) && !flags.isSnoozed(threadId) && hasUnread
            if (allowed) {
                val participant = graph.contactsLookup.lookup(address)
                val tone = reminderTone(history, settings, flags, threadId)
                IncomingSmsNotifier.notifyIncoming(
                    context = application,
                    threadId = threadId,
                    address = address,
                    contactId = participant.contactId,
                    title = participant.label,
                    history = history,
                    hideContent =
                        graph.observeSecurity().first().hideNotificationPreviews ||
                            flags.isLocked(threadId) ||
                            flags.hidesPreview(threadId),
                    reminderDelayMillis = reminderMinutes.toLong() * MILLIS_PER_MINUTE,
                    soundUri = tone.soundUri,
                    vibrate = tone.vibrate,
                    reminder = true,
                )
            }
        }
    }

    private fun reminderTone(
        history: List<Message>,
        settings: AppSettings,
        flags: ConversationFlags,
        threadId: Long,
    ): NotificationTone =
        notificationToneFor(
            settings = settings,
            subscriptionId = history.lastOrNull { message -> !message.isOutgoing }?.subscriptionId,
            chatSoundUri = flags.soundUri(threadId),
            chatVibrationOff = flags.isVibrationOff(threadId),
        )

    private companion object {
        const val TAG = "UnreadReminder"
        const val MILLIS_PER_MINUTE = 60_000L
    }
}
