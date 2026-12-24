package com.m4isper.messagesapp.presentation.backup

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

/** Будильник автобэкапа: сохраняет JSON в выбранную папку и ставит следующий будильник. */
class AutoBackupReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught") // Фоновая ошибка не должна ронять процесс.
    override fun onReceive(
        context: Context,
        intent: Intent?,
    ) {
        if (intent?.action != ACTION_BACKUP) return
        val application = context.applicationContext as? MessagesApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                application.appGraph.runAutoBackup()
            } catch (e: Exception) {
                Log.e(TAG, "Auto backup failed", e)
            } finally {
                // Следующий запуск — через текущий интервал; выключили — будильник снимается.
                val interval =
                    runCatching {
                        application.appGraph
                            .observeSettings()
                            .first()
                            .autoBackupIntervalDays
                    }.getOrNull()
                if (interval != null) AutoBackupAlarmScheduler.schedule(application, interval)
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_BACKUP = "com.m4isper.messagesapp.action.AUTO_BACKUP"
        private const val TAG = "AutoBackupReceiver"
    }
}
