package com.m4isper.messagesapp.presentation.chat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.di.AppGraph
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.model.nextOccurrence
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.scheduled.ScheduledAttachmentFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.DayOfWeek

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
                deliver(application, id, intent)
            } catch (e: Exception) {
                Log.e(TAG, "Scheduled send failed, will retry", e)
                scheduledMessageOf(intent, id)?.let { message ->
                    ignoreFailure { ScheduledSendAlarmScheduler(application).scheduleRetry(message) }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun deliver(
        application: MessagesApplication,
        id: String,
        intent: Intent,
    ) {
        val graph = application.appGraph
        val message = scheduledMessageOf(intent, id)
        if (message == null) {
            // Испорченная запись не должна висеть и будить приложение вечно.
            graph.cancelScheduledMessage(id)
            return
        }
        val result =
            if (message.isMms) {
                sendMms(application, graph, id, message)
            } else {
                graph.sendMessage(message.threadId, message.address, message.body, message.subscriptionId)
            }
        when (result) {
            null -> Unit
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
    }

    /** Отправляет отложенную MMS из сохранённых файлов; пропавшие вложения отменяют запись (`null`). */
    private suspend fun sendMms(
        application: MessagesApplication,
        graph: AppGraph,
        id: String,
        message: ScheduledMessage,
    ): SendMessageResult? {
        val files = ScheduledAttachmentFiles(application)
        val drafts =
            message.attachments.mapNotNull { attachment ->
                files.load(attachment)?.let { bytes ->
                    MmsAttachmentDraft(
                        contentType = attachment.contentType,
                        fileName = attachment.fileName,
                        data = bytes,
                    )
                }
            }
        if (drafts.size != message.attachments.size) {
            Log.e(TAG, "Scheduled MMS $id is missing attachment files; dropping it")
            graph.cancelScheduledMessage(id)
            return null
        }
        return graph.sendMms(
            threadId = message.threadId,
            addresses = listOf(message.address),
            body = message.body,
            subject = message.subject,
            attachments = drafts,
            subscriptionId = message.subscriptionId,
        )
    }

    private fun scheduledMessageOf(
        intent: Intent,
        id: String,
    ): ScheduledMessage? {
        val address = intent.getStringExtra(EXTRA_ADDRESS)?.trim().orEmpty()
        val body = intent.getStringExtra(EXTRA_BODY)?.trim().orEmpty()
        val subject = intent.getStringExtra(EXTRA_SUBJECT)?.trim().orEmpty()
        val attachments = ScheduledMmsExtras.decode(intent.getStringArrayListExtra(EXTRA_ATTACHMENTS))
        val hasContent = body.isNotBlank() || subject.isNotBlank() || attachments.isNotEmpty()
        if (address.isBlank() || !hasContent) return null
        val subscriptionId =
            if (intent.hasExtra(EXTRA_SUBSCRIPTION_ID)) {
                intent.getIntExtra(EXTRA_SUBSCRIPTION_ID, -1).takeIf { it >= 0 }
            } else {
                null
            }
        val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L).takeIf { it > 0 }
        val sendAtMillis =
            intent.getLongExtra(EXTRA_SEND_AT, 0L).takeIf { it > 0 } ?: System.currentTimeMillis()
        val repeatDays =
            intent
                .getStringExtra(EXTRA_REPEAT_DAYS)
                .orEmpty()
                .split(',')
                .mapNotNull { name -> DayOfWeek.entries.firstOrNull { day -> day.name == name } }
                .toSet()
        return ScheduledMessage(
            id = id,
            address = address,
            body = body,
            sendAtMillis = sendAtMillis,
            subscriptionId = subscriptionId,
            threadId = threadId,
            repeat = RepeatRule.fromName(intent.getStringExtra(EXTRA_REPEAT)),
            repeatDays = repeatDays,
            subject = subject,
            attachments = attachments,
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
        const val EXTRA_REPEAT_DAYS = "com.m4isper.messagesapp.extra.REPEAT_DAYS"
        const val EXTRA_SUBJECT = "com.m4isper.messagesapp.extra.SUBJECT"
        const val EXTRA_ATTACHMENTS = "com.m4isper.messagesapp.extra.ATTACHMENTS"
        private const val TAG = "ScheduledSend"
    }
}
