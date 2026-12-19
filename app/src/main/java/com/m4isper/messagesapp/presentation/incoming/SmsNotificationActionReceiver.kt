package com.m4isper.messagesapp.presentation.incoming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.RemoteInput
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.SendMessageResult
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
        val replyText =
            RemoteInput
                .getResultsFromIntent(intent)
                ?.getCharSequence(IncomingSmsNotifier.KEY_REPLY_TEXT)
                ?.toString()
                ?.trim()
                .orEmpty()
        if (application != null && threadId != null) {
            val isReply = action == ACTION_REPLY && replyText.isNotEmpty()
            if (action == ACTION_MARK_READ || isReply) {
                startWork(
                    application = application,
                    threadId = threadId,
                    action = action,
                    address = intent.getStringExtra(IncomingSmsNotifier.EXTRA_ADDRESS).orEmpty(),
                    replyText = replyText,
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
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            var workDone = false
            try {
                val graph = application.appGraph
                if (action == ACTION_REPLY) {
                    when (val result = graph.sendMessage(threadId, address, replyText)) {
                        is SendMessageResult.Queued -> {
                            graph.markConversationRead(threadId)
                            refreshWidgetsAndShortcuts(application)
                            // Закрываем broadcast сразу, чтобы SystemUI начал завершать
                            // спиннер быстрого ответа.
                            pendingResult.finish()
                            workDone = true
                            // Пока висит спиннер, SystemUI игнорирует cancel: сначала
                            // обновляем уведомление историей с нашим ответом, затем закрываем.
                            updateNotification(application, threadId, address)
                            delay(QUICK_REPLY_DISMISS_DELAY_MS)
                            IncomingSmsNotifier.cancel(application, threadId)
                        }
                        is SendMessageResult.Rejected -> Log.w(TAG, "Quick reply rejected: ${result.reason}")
                    }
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
            IncomingSmsNotifier.notifyIncoming(
                context = application,
                threadId = threadId,
                address = address,
                contactId = participant.contactId,
                title = participant.label,
                history = history,
            )
        }
    }

    companion object {
        const val ACTION_REPLY = "com.m4isper.messagesapp.action.REPLY"
        const val ACTION_MARK_READ = "com.m4isper.messagesapp.action.MARK_READ"
        private const val TAG = "SmsNotificationAction"
        private const val QUICK_REPLY_DISMISS_DELAY_MS = 1500L
    }
}
