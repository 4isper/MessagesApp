package com.m4isper.messagesapp.presentation.incoming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.presentation.widget.refreshWidgetsAndShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Будильник автоповтора: переотправляет всё ещё упавшее SMS/MMS с его SIM.
 * Успех убирает уведомление «не отправлено», отказ планирует следующую попытку;
 * если сообщение уже отправлено или удалено, счётчик и уведомление очищаются.
 */
class AutoRetryReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught") // Фоновый приёмник не должен ронять процесс.
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication
        if (intent.action == ACTION_AUTO_RETRY && application != null) {
            val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L)
            val messageId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L)
            val isMms = intent.getBooleanExtra(EXTRA_IS_MMS, false)
            if (threadId > 0 && messageId > 0) {
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        retry(application, threadId, messageId, isMms)
                    } catch (e: Exception) {
                        Log.e(TAG, "Auto retry failed for message $messageId", e)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private suspend fun retry(
        application: MessagesApplication,
        threadId: Long,
        messageId: Long,
        isMms: Boolean,
    ) {
        val graph = application.appGraph
        val autoRetry = graph.failedSendAutoRetry
        if (!graph.observeSettings().first().autoRetryFailed) {
            autoRetry.clear(messageId, isMms)
            return
        }
        val message =
            runCatching {
                graph
                    .observeMessages(threadId)
                    .first()
                    .firstOrNull { item -> item.id == messageId && item.isMms == isMms }
            }.getOrNull()
        if (message == null || message.status != MessageStatus.FAILED) {
            autoRetry.clear(messageId, isMms)
            SendFailedNotifier.cancel(application, threadId)
            return
        }
        when (val result = graph.retryMessage(message, message.subscriptionId)) {
            is SendMessageResult.Queued -> {
                SendFailedNotifier.cancel(application, threadId)
                refreshWidgetsAndShortcuts(application)
            }
            is SendMessageResult.Rejected -> {
                Log.w(TAG, "Auto retry rejected: ${result.reason}")
                autoRetry.scheduleNext(threadId, messageId, isMms)
            }
        }
    }

    companion object {
        const val ACTION_AUTO_RETRY = "com.m4isper.messagesapp.action.AUTO_RETRY"
        const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.SCHEDULED_THREAD_ID"
        const val EXTRA_MESSAGE_ID = "com.m4isper.messagesapp.extra.AUTO_RETRY_MESSAGE_ID"
        const val EXTRA_IS_MMS = "com.m4isper.messagesapp.extra.AUTO_RETRY_IS_MMS"
        private const val TAG = "AutoRetry"
    }
}
