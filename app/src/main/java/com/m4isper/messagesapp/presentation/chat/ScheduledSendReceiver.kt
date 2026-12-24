package com.m4isper.messagesapp.presentation.chat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.model.nextOccurrence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Будильник отложенного SMS: отправляет сообщение и убирает запись после
 * успешной постановки в очередь. Временный отказ (радио выключено, нет SIM)
 * не теряет сообщение: запись остаётся, а будильник повторяет попытку позже.
 */
class ScheduledSendReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught") // Приёмник не должен ронять процесс из-за фоновой ошибки.
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication ?: return
        val id = intent.getStringExtra(EXTRA_ID)?.takeIf { it.isNotBlank() } ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val graph = application.appGraph
                val message = scheduledMessageOf(intent, id)
                if (message == null) {
                    // Испорченная запись не должна висеть и будить приложение вечно.
                    graph.cancelScheduledMessage(id)
                    return@launch
                }
                val result = graph.sendMessage(message.threadId, message.address, message.body, message.subscriptionId)
                when (result) {
                    is SendMessageResult.Queued -> {
                        val next = message.nextOccurrence(System.currentTimeMillis())
                        if (next == null) {
                            graph.cancelScheduledMessage(id)
                        } else {
                            graph.updateScheduledMessage(next)
                            ScheduledSendAlarmScheduler(application).schedule(next)
                        }
                    }
                    is SendMessageResult.Rejected -> {
                        Log.w(TAG, "Scheduled message rejected, will retry: ${result.reason}")
                        ScheduledSendAlarmScheduler(application).scheduleRetry(message)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Scheduled send failed, will retry", e)
                scheduledMessageOf(intent, id)?.let { message ->
                    runCatching { ScheduledSendAlarmScheduler(application).scheduleRetry(message) }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun scheduledMessageOf(
        intent: Intent,
        id: String,
    ): ScheduledMessage? {
        val address = intent.getStringExtra(EXTRA_ADDRESS)?.trim().orEmpty()
        val body = intent.getStringExtra(EXTRA_BODY)?.trim().orEmpty()
        if (address.isBlank() || body.isBlank()) return null
        val subscriptionId =
            if (intent.hasExtra(EXTRA_SUBSCRIPTION_ID)) {
                intent.getIntExtra(EXTRA_SUBSCRIPTION_ID, -1).takeIf { it >= 0 }
            } else {
                null
            }
        val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L).takeIf { it > 0 }
        val sendAtMillis =
            intent.getLongExtra(EXTRA_SEND_AT, 0L).takeIf { it > 0 } ?: System.currentTimeMillis()
        return ScheduledMessage(
            id = id,
            address = address,
            body = body,
            sendAtMillis = sendAtMillis,
            subscriptionId = subscriptionId,
            threadId = threadId,
            repeat = RepeatRule.fromName(intent.getStringExtra(EXTRA_REPEAT)),
        )
    }

    companion object {
        const val ACTION_SEND_SCHEDULED = "com.m4isper.messagesapp.action.SEND_SCHEDULED"
        const val EXTRA_ID = "com.m4isper.messagesapp.extra.SCHEDULED_ID"
        const val EXTRA_ADDRESS = "com.m4isper.messagesapp.extra.ADDRESS"
        const val EXTRA_BODY = "com.m4isper.messagesapp.extra.BODY"
        const val EXTRA_SUBSCRIPTION_ID = "com.m4isper.messagesapp.extra.SUBSCRIPTION_ID"
        const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.THREAD_ID"
        const val EXTRA_SEND_AT = "com.m4isper.messagesapp.extra.SEND_AT"
        const val EXTRA_REPEAT = "com.m4isper.messagesapp.extra.REPEAT"
        private const val TAG = "ScheduledSend"
    }
}
