package com.m4isper.messagesapp.presentation.incoming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.IncomingSmsPart
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.SavedIncomingSms
import com.m4isper.messagesapp.domain.model.notificationToneFor
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.widget.refreshWidgetsAndShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Приём входящих SMS. Система шлёт SMS_DELIVER только SMS-приложению
 * по умолчанию; части multipart-сообщения склеиваются в IncomingSmsHandler.
 */
class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication
        val parts = incomingParts(intent)
        if (application != null && parts.isNotEmpty()) {
            deliver(application, parts)
        }
    }

    private fun incomingParts(intent: Intent): List<IncomingSmsPart> {
        val messages =
            if (intent.action == Telephony.Sms.Intents.SMS_DELIVER_ACTION) {
                Telephony.Sms.Intents.getMessagesFromIntent(intent)
            } else {
                null
            }
        val subscriptionId = intent.getIntExtra(EXTRA_SUBSCRIPTION, -1).takeIf { it >= 0 }
        return messages.orEmpty().mapNotNull { message ->
            val address =
                message.originatingAddress
                    ?: message.displayOriginatingAddress
                    ?: return@mapNotNull null
            IncomingSmsPart(
                address = address,
                body = message.messageBody.orEmpty(),
                timestampMillis = message.timestampMillis,
                subscriptionId = subscriptionId,
            )
        }
    }

    // Приёмник не должен падать ни при каких ошибках провайдера: исключение
    // логируется, а система получает finish() в finally. internal — для Robolectric-тестов.
    @Suppress("TooGenericExceptionCaught")
    internal fun deliver(
        application: MessagesApplication,
        parts: List<IncomingSmsPart>,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val saved = application.appGraph.incomingSmsHandler.save(parts)
                saved.forEach { sms -> handleSaved(application, sms) }
                if (saved.isNotEmpty()) refreshWidgetsAndShortcuts(application)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to store incoming SMS", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleSaved(
        application: MessagesApplication,
        sms: SavedIncomingSms,
    ) {
        val graph = application.appGraph
        // Заблокированный номер или стоп-слово: сообщение остаётся в провайдере, но не всплывает.
        if (graph.isMessageBlocked(sms.address, sms.body)) return
        // Спам-правила: тихо кладём отправителя в папку «Спам», без уведомления и архива.
        val knownContact = graph.contactsLookup.lookup(sms.address).contactId != null
        when {
            graph.isSpamMessage(sms.address, sms.body, knownContact) ->
                graph.setSpamAddress(sms.address, spam = true)
            else -> {
                showSavedConversation(application, sms, knownContact)
                ignoreFailure { graph.forwardIncoming(sms.address, sms.body, sms.subscriptionId) }
            }
        }
    }

    /** Обычное входящее: возвращает диалог из архива и уведомляет, если это уместно. */
    private suspend fun showSavedConversation(
        application: MessagesApplication,
        sms: SavedIncomingSms,
        knownContact: Boolean,
    ) {
        val graph = application.appGraph
        val chatOpen = VisibleChat.threadId == sms.threadId
        val archiveByRule = !chatOpen && graph.shouldArchiveIncoming(sms.address, sms.body)
        graph.setConversationArchived(sms.threadId, archived = archiveByRule)
        val settings = graph.observeSettings().first()
        // Открытую переписку не уведомляем: она уже на экране и будет прочитана.
        // Автоархивируемые по правилу сообщения тоже не будят и не получают автоответ.
        if (!chatOpen && !archiveByRule) {
            ignoreFailure {
                graph.autoReply(sms.threadId, sms.address, sms.body, sms.subscriptionId, knownContact)
            }
            if (settings.notificationsEnabled) notifyAbout(application, sms, settings)
        }
    }

    private suspend fun notifyAbout(
        application: MessagesApplication,
        sms: SavedIncomingSms,
        settings: AppSettings,
    ) {
        val graph = application.appGraph
        val participant = graph.contactsLookup.lookup(sms.address)
        val flags = graph.observeConversationFlags().first()
        // Отложенный чат молчит до срока: сообщения копятся в провайдере и счётчике.
        if (flags.isSnoozed(sms.threadId)) return
        // Закрытый чат или чат со скрытым превью не показывает отправителя и текст в шторке.
        val hideContent =
            graph.observeSecurity().first().hideNotificationPreviews ||
                flags.isLocked(sms.threadId) ||
                flags.hidesPreview(sms.threadId)
        val tone =
            notificationToneFor(
                settings = settings,
                subscriptionId = sms.subscriptionId,
                chatSoundUri = flags.soundUri(sms.threadId),
                chatVibrationOff = flags.isVibrationOff(sms.threadId),
            )
        IncomingSmsNotifier.notifyIncoming(
            context = application,
            threadId = sms.threadId,
            address = sms.address,
            contactId = participant.contactId,
            title = participant.label,
            history = historyOf(application, sms),
            muted = flags.isMuted(sms.threadId) || graph.isQuietForThread(sms.threadId, settings, flags),
            hideContent = hideContent,
            reminderDelayMillis = settings.unreadReminderMinutes.toLong() * MILLIS_PER_MINUTE,
            soundUri = tone.soundUri,
            vibrate = tone.vibrate,
        )
    }

    private suspend fun historyOf(
        application: MessagesApplication,
        sms: SavedIncomingSms,
    ): List<Message> =
        runCatching { application.appGraph.observeMessages.recent(sms.threadId, NOTIFICATION_HISTORY_LIMIT) }
            .getOrElse { error ->
                Log.w(TAG, "Falling back to a single-message notification", error)
                listOf(
                    Message(
                        id = 0L,
                        threadId = sms.threadId,
                        address = sms.address,
                        body = sms.body,
                        timestampMillis = System.currentTimeMillis(),
                        direction = MessageDirection.INCOMING,
                        status = MessageStatus.RECEIVED,
                        isRead = false,
                    ),
                )
            }

    private companion object {
        const val TAG = "SmsDeliverReceiver"
        const val EXTRA_SUBSCRIPTION = "subscription"
        const val MILLIS_PER_MINUTE = 60_000L
        const val NOTIFICATION_HISTORY_LIMIT = 8
    }
}
