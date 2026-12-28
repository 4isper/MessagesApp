package com.m4isper.messagesapp.presentation.incoming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.MmsNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Приём WAP-push уведомления о входящей MMS (обязательный компонент роли
 * SMS-приложения). Разбирает M-Notification.ind и просит системный MmsService
 * скачать PDU; сеть открывает телефонный процесс, у приложения нет INTERNET.
 */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication
        val pdu = intent.getByteArrayExtra(EXTRA_DATA)
        if (intent.action == Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION && application != null && pdu != null) {
            val subscriptionId = intent.getIntExtra(EXTRA_SUBSCRIPTION, -1).takeIf { it >= 0 }
            deliver(application, pdu, subscriptionId)
        }
    }

    @Suppress("TooGenericExceptionCaught") // Фоновый приёмник не должен ронять процесс.
    private fun deliver(
        application: MessagesApplication,
        pdu: ByteArray,
        subscriptionId: Int?,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                handleNotification(application, pdu, subscriptionId)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to handle MMS push", e)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    private suspend fun handleNotification(
        application: MessagesApplication,
        pdu: ByteArray,
        subscriptionId: Int?,
    ) {
        val graph = application.appGraph
        val parsed = graph.mmsRepository.parseNotification(pdu)
        when {
            parsed == null -> {
                val handled = graph.mmsRepository.handleReport(pdu)
                if (handled) Log.i(TAG, "MMS report stored") else Log.w(TAG, "Unrecognized MMS push")
            }
            isExpired(parsed) -> Log.i(TAG, "MMS notification is expired")
            else -> {
                val notification = parsed.copy(subscriptionId = subscriptionId ?: parsed.subscriptionId)
                if (!graph.isMessageBlocked(notification.from, notification.subject)) {
                    markSpamIfNeeded(application, notification)
                    graph.mmsRepository.startDownload(notification)
                }
            }
        }
    }

    /** Спам-правила применяются до загрузки: такой диалог потом молча уйдёт в папку «Спам». */
    private suspend fun markSpamIfNeeded(
        application: MessagesApplication,
        notification: MmsNotification,
    ) {
        if (notification.from.isBlank()) return
        val graph = application.appGraph
        val knownContact = graph.contactsLookup.lookup(notification.from).contactId != null
        if (graph.isSpamMessage(notification.from, notification.subject, knownContact)) {
            graph.setSpamAddress(notification.from, spam = true)
        }
    }

    private fun isExpired(notification: MmsNotification): Boolean {
        val expires = notification.expiresAtMillis
        return expires != null && expires <= System.currentTimeMillis()
    }

    private companion object {
        const val TAG = "MmsReceiver"
        const val EXTRA_DATA = "data"
        const val EXTRA_SUBSCRIPTION = "subscription"
    }
}
