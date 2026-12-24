package com.m4isper.messagesapp.presentation.retention

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Ежедневная очистка сообщений по сроку хранения и старых кодов подтверждения. */
class RetentionReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught") // Фоновая ошибка не должна ронять процесс.
    override fun onReceive(
        context: Context,
        intent: Intent?,
    ) {
        if (intent?.action != ACTION_CLEAN) return
        val application = context.applicationContext as? MessagesApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                application.appGraph.retentionCleaner.clean()
            } catch (e: Exception) {
                Log.e(TAG, "Retention cleanup failed", e)
            } finally {
                RetentionAlarmScheduler.schedule(application)
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CLEAN = "com.m4isper.messagesapp.action.RETENTION_CLEAN"

        /** Запускает очистку сразу после смены настроек хранения. */
        fun cleanNow(context: Context) {
            val intent =
                Intent(context, RetentionReceiver::class.java).apply {
                    action = ACTION_CLEAN
                }
            context.sendBroadcast(intent)
        }

        private const val TAG = "RetentionReceiver"
    }
}
