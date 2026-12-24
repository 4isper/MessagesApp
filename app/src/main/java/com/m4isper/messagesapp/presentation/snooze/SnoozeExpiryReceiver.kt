package com.m4isper.messagesapp.presentation.snooze

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Срок отложенного чата истёк: снимаем флаг, и поток списка возвращает диалог
 * в обычный раздел с накопленным счётчиком непрочитанных.
 */
class SnoozeExpiryReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught") // Приёмник не должен ронять процесс из-за фоновой ошибки.
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val threadId =
            intent
                .takeIf { it.action == SnoozeAlarmScheduler.ACTION_SNOOZE_EXPIRED }
                ?.getLongExtra(SnoozeAlarmScheduler.EXTRA_THREAD_ID, -1L)
                ?.takeIf { it > 0 }
                ?: return
        val application = context.applicationContext as? MessagesApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                application.appGraph.clearConversationSnooze(threadId)
            } catch (e: Exception) {
                Log.e(TAG, "Couldn't wake a snoozed conversation", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "SnoozeExpiry"
    }
}
