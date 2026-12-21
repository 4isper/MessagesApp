package com.m4isper.messagesapp.presentation.incoming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Асинхронный провал отправки из фона: показывает уведомление с Retry, если чат закрыт. */
class SmsSendFailedReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication ?: return
        val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L)
        val messageId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L)
        if (threadId <= 0 || messageId <= 0) return
        val address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        notifyIfNeeded(application, threadId, messageId, address, body)
    }

    // Действие из фона не должно ронять процесс: любая ошибка логируется.
    @Suppress("TooGenericExceptionCaught")
    private fun notifyIfNeeded(
        application: MessagesApplication,
        threadId: Long,
        messageId: Long,
        address: String,
        body: String,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val graph = application.appGraph
                val shouldNotify =
                    VisibleChat.threadId != threadId && graph.observeSettings().first().notificationsEnabled
                if (shouldNotify) {
                    val title = graph.contactsLookup.lookup(address).label
                    val hideContent = graph.observeSecurity().first().hideNotificationPreviews
                    SendFailedNotifier.notifyFailed(
                        context = application,
                        threadId = threadId,
                        messageId = messageId,
                        address = address,
                        title = title,
                        body = body,
                        hideContent = hideContent,
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed-send notification error", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        // Те же имена, что у data-приёмника SmsSentReceiver: передача идёт широковещанием.
        const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.THREAD_ID"
        const val EXTRA_MESSAGE_ID = "com.m4isper.messagesapp.extra.MESSAGE_ID"
        const val EXTRA_ADDRESS = "com.m4isper.messagesapp.extra.ADDRESS"
        const val EXTRA_BODY = "com.m4isper.messagesapp.extra.BODY"
        const val TAG = "SmsSendFailedReceiver"
    }
}
