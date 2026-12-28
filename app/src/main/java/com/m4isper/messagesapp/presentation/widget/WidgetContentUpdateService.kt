package com.m4isper.messagesapp.presentation.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import com.m4isper.messagesapp.presentation.shortcuts.ConversationShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Сообщения меняются и вне приложения: другой SMS-клиент, восстановление из
 * резервной копии, системная очистка. Виджеты об этом не узнают и ждали бы
 * очередных 30 минут, поэтому просим JobScheduler разбудить нас по изменению
 * SMS-провайдера — в том числе когда процесса приложения уже нет. Задача
 * разовая: после срабатывания ставим следующую.
 */
class WidgetContentUpdateService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        val context = applicationContext
        // Триггерная задача одноразовая: ставим следующую до начала работы.
        WidgetContentTriggers.schedule(context)
        // Обновляем здесь же и держим задачу до конца: систему процесс может убить
        // сразу после возврата из onStartJob, отложенное вещание бы потерялось.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                publishAndUpdateIfChanged(context)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    /** Провайдер меняли не через приложение: перечитываем список и обновляем, если он изменился. */
    private suspend fun publishAndUpdateIfChanged(context: Context) {
        val active = WidgetConversations.load(context)
        val locked = WidgetConversations.isLocked(context)
        if (!WidgetConversations.publish(context, active, locked)) return
        ConversationShortcuts.update(context, active, enabled = !locked)
        updateAllWidgets(context)
    }

    override fun onStopJob(params: JobParameters?): Boolean = true
}

/** Постановка и снятие задачи, которая слушает изменения SMS-провайдера. */
object WidgetContentTriggers {
    private const val JOB_ID = 4207

    /** Минимальная пауза после изменения: провайдер присылает пачку уведомлений. */
    private const val UPDATE_DELAY_MILLIS = 5_000L

    /** Дольше этого не откладываем, даже если изменения продолжают идти. */
    private const val MAX_DELAY_MILLIS = 60_000L

    private val CONVERSATIONS_URI: Uri = Uri.parse("content://mms-sms/conversations")

    fun schedule(context: Context) {
        val app = context.applicationContext
        if (!anyWidgetsPinned(app)) {
            cancel(app)
            return
        }
        val job =
            JobInfo
                .Builder(
                    JOB_ID,
                    ComponentName(app, WidgetContentUpdateService::class.java),
                ).addTriggerContentUri(
                    JobInfo.TriggerContentUri(
                        Telephony.Sms.CONTENT_URI,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS,
                    ),
                ).addTriggerContentUri(
                    JobInfo.TriggerContentUri(
                        CONVERSATIONS_URI,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS,
                    ),
                ).setTriggerContentUpdateDelay(UPDATE_DELAY_MILLIS)
                .setTriggerContentMaxDelay(MAX_DELAY_MILLIS)
                // Persisted-задачи не поддерживают content-trigger'ы, поэтому после
                // перезагрузки задачу ставит заново boot-receiver.
                .build()
        app.getSystemService(JobScheduler::class.java)?.schedule(job)
    }

    fun cancel(context: Context) {
        context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
    }
}
