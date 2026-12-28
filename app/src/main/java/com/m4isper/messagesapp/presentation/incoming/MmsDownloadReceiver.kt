package com.m4isper.messagesapp.presentation.incoming

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.di.AppGraph
import com.m4isper.messagesapp.domain.conversations.matchingForwardRules
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.DownloadedMms
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad
import com.m4isper.messagesapp.domain.model.MmsDownloadContract
import com.m4isper.messagesapp.domain.model.notificationToneFor
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.widget.refreshWidgetsAndShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Результат системной загрузки MMS: при успехе разбирает PDU, сохраняет MMS
 * в провайдер и уведомляет (с учётом блокировок, спама, mute и замка), при
 * MMS_ERROR_RETRY планирует повтор через минуту.
 */
class MmsDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication
        val requestId = intent.getStringExtra(MmsDownloadContract.EXTRA_REQUEST_ID)
        val action = intent.action
        if (application != null && requestId != null && action != null) {
            deliver(application, action, requestId, getResultCode())
        }
    }

    @Suppress("TooGenericExceptionCaught") // Фоновый приёмник не должен ронять процесс.
    private fun deliver(
        application: MessagesApplication,
        action: String,
        requestId: String,
        resultCode: Int,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    MmsDownloadContract.ACTION_RESULT -> onDownloadResult(application, requestId, resultCode)
                    MmsDownloadContract.ACTION_RETRY -> onRetry(application, requestId)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process MMS download result", e)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    private suspend fun onDownloadResult(
        application: MessagesApplication,
        requestId: String,
        resultCode: Int,
    ) {
        val repository = application.appGraph.mmsRepository
        if (resultCode == Activity.RESULT_OK) {
            val downloaded = repository.completeDownload(requestId)
            if (downloaded != null) {
                refreshWidgetsAndShortcuts(application)
                onStored(application, downloaded)
            } else {
                Log.w(TAG, "Downloaded MMS is invalid; request $requestId dropped")
            }
        } else {
            val retry = repository.failDownload(requestId, resultCode)
            if (retry) scheduleRetry(application, requestId) else Log.w(TAG, "MMS download failed: $resultCode")
        }
    }

    private suspend fun onRetry(
        application: MessagesApplication,
        requestId: String,
    ) {
        val started = application.appGraph.mmsRepository.retryDownload(requestId)
        if (!started) Log.w(TAG, "MMS retry $requestId did not start")
    }

    /**
     * Пересылает MMS по правилам: если правило сработало, вложения из провайдера
     * пережимаются пресетом качества и уходят как новая MMS; без вложений —
     * прежним текстовым SMS.
     */
    private suspend fun forwardStoredMms(
        graph: AppGraph,
        downloaded: DownloadedMms,
        text: String,
    ) {
        val rules = graph.observeForwardRules().first()
        if (matchingForwardRules(downloaded.sender, text, rules).isEmpty()) return
        val message =
            runCatching {
                graph
                    .observeMessages(downloaded.threadId)
                    .first()
                    .firstOrNull { item -> item.id == downloaded.mmsId && item.isMms }
            }.getOrNull()
        val quality = graph.observeSettings().first().mmsQuality
        val drafts =
            message
                ?.attachments
                .orEmpty()
                .mapNotNull { attachment ->
                    val uri = "content://mms/part/${attachment.partId}"
                    (graph.loadMmsAttachment(uri, quality) as? MmsAttachmentLoad.Loaded)?.attachment
                }
        if (drafts.isNotEmpty()) {
            graph.forwardIncoming(
                address = downloaded.sender,
                body = downloaded.body,
                subscriptionId = downloaded.subscriptionId,
                subject = downloaded.subject,
                attachments = drafts,
            )
        } else {
            graph.forwardIncoming(downloaded.sender, text, downloaded.subscriptionId)
        }
    }

    /** Обработка сохранённой MMS после загрузки; internal — для Robolectric-тестов. */
    internal suspend fun onStored(
        application: MessagesApplication,
        downloaded: DownloadedMms,
    ) {
        val graph = application.appGraph
        val text =
            listOf(downloaded.subject, downloaded.body)
                .filter { it.isNotBlank() }
                .joinToString(separator = "\n")
        if (graph.isMessageBlocked(downloaded.sender, text)) return
        val knownContact = graph.contactsLookup.lookup(downloaded.sender).contactId != null
        if (graph.isSpamMessage(downloaded.sender, text, knownContact)) {
            graph.setSpamAddress(downloaded.sender, spam = true)
            return
        }
        ignoreFailure { forwardStoredMms(graph, downloaded, text) }
        val chatOpen = VisibleChat.threadId == downloaded.threadId
        val archiveByRule = !chatOpen && graph.shouldArchiveIncoming(downloaded.sender, text)
        graph.setConversationArchived(downloaded.threadId, archived = archiveByRule)
        val settings = graph.observeSettings().first()
        if (!chatOpen && !archiveByRule) {
            ignoreFailure {
                graph.autoReply(
                    downloaded.threadId,
                    downloaded.sender,
                    text,
                    downloaded.subscriptionId,
                    knownContact,
                )
            }
            if (settings.notificationsEnabled) notifyAbout(application, downloaded, settings)
        }
    }

    private suspend fun notifyAbout(
        application: MessagesApplication,
        downloaded: DownloadedMms,
        settings: AppSettings,
    ) {
        val graph = application.appGraph
        val participant = graph.contactsLookup.lookup(downloaded.sender)
        val flags = graph.observeConversationFlags().first()
        if (flags.isSnoozed(downloaded.threadId)) return
        val tone =
            notificationToneFor(
                settings = settings,
                subscriptionId = downloaded.subscriptionId,
                chatSoundUri = flags.soundUri(downloaded.threadId),
                chatVibrationOff = flags.isVibrationOff(downloaded.threadId),
            )
        IncomingSmsNotifier.notifyIncoming(
            context = application,
            threadId = downloaded.threadId,
            address = downloaded.sender,
            contactId = participant.contactId,
            title = participant.label,
            history = historyOf(application, downloaded),
            muted =
                flags.isMuted(downloaded.threadId) ||
                    graph.isQuietForThread(downloaded.threadId, settings, flags),
            hideContent =
                graph.observeSecurity().first().hideNotificationPreviews ||
                    flags.isLocked(downloaded.threadId) ||
                    flags.hidesPreview(downloaded.threadId),
            reminderDelayMillis = settings.unreadReminderMinutes.toLong() * MILLIS_PER_MINUTE,
            soundUri = tone.soundUri,
            vibrate = tone.vibrate,
        )
    }

    private suspend fun historyOf(
        application: MessagesApplication,
        downloaded: DownloadedMms,
    ): List<Message> =
        runCatching { application.appGraph.observeMessages(downloaded.threadId).first() }
            .getOrElse { error ->
                Log.w(TAG, "Falling back to a single-MMS notification", error)
                listOf(fallbackMessage(downloaded))
            }

    private fun fallbackMessage(downloaded: DownloadedMms): Message =
        Message(
            id = 0L,
            threadId = downloaded.threadId,
            address = downloaded.sender,
            body =
                listOf(downloaded.subject, downloaded.body)
                    .filter { it.isNotBlank() }
                    .joinToString(separator = "\n"),
            timestampMillis = System.currentTimeMillis(),
            direction = MessageDirection.INCOMING,
            status = MessageStatus.RECEIVED,
            isRead = false,
            isMms = true,
        )

    private fun scheduleRetry(
        context: Context,
        requestId: String,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent =
            Intent(context, MmsDownloadReceiver::class.java)
                .setAction(MmsDownloadContract.ACTION_RETRY)
                .putExtra(MmsDownloadContract.EXTRA_REQUEST_ID, requestId)
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                requestId.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        alarm.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + RETRY_DELAY_MS,
            pendingIntent,
        )
    }

    private companion object {
        const val TAG = "MmsDownloadReceiver"
        const val RETRY_DELAY_MS = 60_000L
        const val MILLIS_PER_MINUTE = 60_000L
    }
}
