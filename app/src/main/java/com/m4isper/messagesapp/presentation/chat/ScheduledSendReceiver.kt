package com.m4isper.messagesapp.presentation.chat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.SendMessageResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Будильник отложенного SMS: отправляет сообщение через тот же SendMessageUseCase и убирает запись. */
class ScheduledSendReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught") // Приёмник не должен ронять процесс из-за фоновой ошибки.
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication ?: return
        val id = intent.getStringExtra(EXTRA_ID)?.takeIf { it.isNotBlank() } ?: return
        val address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val subscriptionId =
            if (intent.hasExtra(EXTRA_SUBSCRIPTION_ID)) {
                intent.getIntExtra(EXTRA_SUBSCRIPTION_ID, -1).takeIf {
                    it >=
                        0
                }
            } else {
                null
            }
        val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L).takeIf { it > 0 }
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val graph = application.appGraph
                if (address.isNotBlank() && body.isNotBlank()) {
                    when (val result = graph.sendMessage(threadId, address, body, subscriptionId)) {
                        is SendMessageResult.Queued -> Unit
                        is SendMessageResult.Rejected -> Log.w(TAG, "Scheduled message rejected: ${result.reason}")
                    }
                }
                graph.cancelScheduledMessage(id)
            } catch (e: Exception) {
                Log.e(TAG, "Scheduled send failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SEND_SCHEDULED = "com.m4isper.messagesapp.action.SEND_SCHEDULED"
        const val EXTRA_ID = "com.m4isper.messagesapp.extra.SCHEDULED_ID"
        const val EXTRA_ADDRESS = "com.m4isper.messagesapp.extra.ADDRESS"
        const val EXTRA_BODY = "com.m4isper.messagesapp.extra.BODY"
        const val EXTRA_SUBSCRIPTION_ID = "com.m4isper.messagesapp.extra.SUBSCRIPTION_ID"
        const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.THREAD_ID"
        private const val TAG = "ScheduledSend"
    }
}
