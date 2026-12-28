package com.m4isper.messagesapp.presentation.chat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.presentation.backup.AutoBackupAlarmScheduler
import com.m4isper.messagesapp.presentation.backup.AutoBackupNotifier
import com.m4isper.messagesapp.presentation.retention.RetentionAlarmScheduler
import com.m4isper.messagesapp.presentation.snooze.SnoozeAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Будильники AlarmManager не переживают перезагрузку и обновление приложения,
 * поэтому после старта системы восстанавливаем их из локального хранилища.
 */
class ScheduledSendBootReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught") // Фоновая ошибка не должна ронять процесс.
    override fun onReceive(
        context: Context,
        intent: Intent?,
    ) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val application = context.applicationContext as? MessagesApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val messages = application.appGraph.observeScheduledMessages().first()
                val scheduler = ScheduledSendAlarmScheduler(application)
                messages.forEach(scheduler::schedule)
                val flags = application.appGraph.observeConversationFlags().first()
                val now = System.currentTimeMillis()
                val snoozeScheduler = SnoozeAlarmScheduler(application)
                flags.snoozedUntilMillis.forEach { (threadId, until) ->
                    if (until > now) snoozeScheduler.schedule(threadId, until)
                }
                RetentionAlarmScheduler.schedule(application)
                val settings = application.appGraph.observeSettings().first()
                AutoBackupAlarmScheduler.schedule(application, settings.autoBackupIntervalDays)
                AutoBackupNotifier.sync(application, settings)
            } catch (e: Exception) {
                Log.e(TAG, "Couldn't restore scheduled messages", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "ScheduledBoot"
    }
}
