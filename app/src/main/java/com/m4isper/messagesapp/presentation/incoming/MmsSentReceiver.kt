package com.m4isper.messagesapp.presentation.incoming

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.di.AppGraph
import com.m4isper.messagesapp.domain.model.MmsSendContract
import com.m4isper.messagesapp.domain.model.MmsSendOutcome
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.widget.refreshWidgetsAndShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Результат отправки MMS от системного MmsService: успех оставляет Sent-строку
 * системы и убирает нашу outbox-строку, MMS_ERROR_RETRY планирует повтор через
 * минуту, окончательный провал показывает уведомление «не отправлено», если чат
 * закрыт.
 */
class MmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val application = context.applicationContext as? MessagesApplication
        val action = intent.action
        val request = intent.mmsSendRequest()
        if (application != null && action != null && request != null) {
            val resultCode = getResultCode()
            val systemRowUri = intent.getStringExtra(MmsSendContract.EXTRA_SYSTEM_ROW_URI)
            deliver(application, action, request, resultCode, systemRowUri)
        }
    }

    @Suppress("TooGenericExceptionCaught") // Фоновый приёмник не должен ронять процесс.
    private fun deliver(
        application: MessagesApplication,
        action: String,
        request: MmsSendRequest,
        resultCode: Int,
        systemRowUri: String?,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val graph = application.appGraph
                when (action) {
                    MmsSendContract.ACTION_RESULT -> onResult(application, graph, request, resultCode, systemRowUri)
                    MmsSendContract.ACTION_RETRY -> onRetry(application, graph, request)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process MMS send result", e)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    private suspend fun onResult(
        application: MessagesApplication,
        graph: AppGraph,
        request: MmsSendRequest,
        resultCode: Int,
        systemRowUri: String?,
    ) {
        when (graph.mmsSender.completeSend(request, resultCode, systemRowUri)) {
            MmsSendOutcome.SENT -> {
                Log.i(TAG, "MMS ${request.requestId} sent")
                ignoreFailure { graph.failedSendAutoRetry.clear(request.mmsRowId, isMms = true) }
                refreshWidgetsAndShortcuts(application)
            }
            MmsSendOutcome.RETRY -> {
                Log.w(TAG, "MMS ${request.requestId} will retry (attempt ${request.attempts})")
                scheduleRetry(application, request.copy(attempts = request.attempts + 1))
            }
            MmsSendOutcome.FAILED -> {
                Log.w(TAG, "MMS ${request.requestId} failed: result=$resultCode")
                refreshWidgetsAndShortcuts(application)
                onPermanentFailure(application, graph, request)
            }
        }
    }

    private suspend fun onRetry(
        application: MessagesApplication,
        graph: AppGraph,
        request: MmsSendRequest,
    ) {
        val started = graph.mmsSender.dispatch(request)
        if (!started) {
            Log.w(TAG, "MMS retry ${request.requestId} did not start")
            refreshWidgetsAndShortcuts(application)
            onPermanentFailure(application, graph, request)
        }
    }

    /** Окончательный провал: планирует автоповтор и показывает уведомление, если чат закрыт. */
    private suspend fun onPermanentFailure(
        application: MessagesApplication,
        graph: AppGraph,
        request: MmsSendRequest,
    ) {
        ignoreFailure { graph.failedSendAutoRetry.scheduleNext(request.threadId, request.mmsRowId, isMms = true) }
        notifyFailedIfNeeded(application, graph, request)
    }

    private suspend fun notifyFailedIfNeeded(
        application: MessagesApplication,
        graph: AppGraph,
        request: MmsSendRequest,
    ) {
        if (VisibleChat.threadId == request.threadId) return
        if (!graph.observeSettings().first().notificationsEnabled) return
        val body =
            runCatching {
                graph
                    .observeMessages(request.threadId)
                    .first()
                    .firstOrNull { message -> message.id == request.mmsRowId && message.isMms }
                    ?.body
                    .orEmpty()
            }.getOrDefault("")
        val broadcast =
            Intent(application, SmsSendFailedReceiver::class.java)
                .setAction(SmsSendFailedReceiver.ACTION_SMS_SEND_FAILED)
                .putExtra(SmsSendFailedReceiver.EXTRA_THREAD_ID, request.threadId)
                .putExtra(SmsSendFailedReceiver.EXTRA_MESSAGE_ID, request.mmsRowId)
                .putExtra(SmsSendFailedReceiver.EXTRA_ADDRESS, request.address)
                .putExtra(SmsSendFailedReceiver.EXTRA_BODY, body)
                .putExtra(SmsSendFailedReceiver.EXTRA_IS_MMS, true)
        application.sendBroadcast(broadcast)
    }

    private fun scheduleRetry(
        context: Context,
        request: MmsSendRequest,
    ) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent =
            Intent(context, MmsSentReceiver::class.java)
                .setAction(MmsSendContract.ACTION_RETRY)
                .apply { putMmsSendRequest(request) }
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                request.requestId.hashCode() + RETRY_REQUEST_OFFSET,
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
        const val TAG = "MmsSentReceiver"
        const val RETRY_DELAY_MS = 60_000L
        const val RETRY_REQUEST_OFFSET = 200_000
    }
}

private fun Intent.mmsSendRequest(): MmsSendRequest? {
    val requestId = getStringExtra(MmsSendContract.EXTRA_REQUEST_ID)?.takeIf { it.isNotBlank() }
    val filePath = getStringExtra(MmsSendContract.EXTRA_FILE_PATH)?.takeIf { it.isNotBlank() }
    val address = getStringExtra(MmsSendContract.EXTRA_ADDRESS)?.takeIf { it.isNotBlank() }
    val rowId = getLongExtra(MmsSendContract.EXTRA_MMS_ROW_ID, -1L)
    val threadId = getLongExtra(MmsSendContract.EXTRA_THREAD_ID, -1L)
    val valid = requestId != null && filePath != null && address != null && rowId > 0 && threadId > 0
    if (!valid) return null
    val subscriptionId =
        if (hasExtra(MmsSendContract.EXTRA_SUBSCRIPTION_ID)) {
            getIntExtra(MmsSendContract.EXTRA_SUBSCRIPTION_ID, -1).takeIf { it >= 0 }
        } else {
            null
        }
    return MmsSendRequest(
        requestId = requireNotNull(requestId),
        filePath = requireNotNull(filePath),
        mmsRowId = rowId,
        threadId = threadId,
        address = requireNotNull(address),
        subscriptionId = subscriptionId,
        attempts = getIntExtra(MmsSendContract.EXTRA_ATTEMPTS, 1).coerceAtLeast(1),
    )
}

private fun Intent.putMmsSendRequest(request: MmsSendRequest) {
    putExtra(MmsSendContract.EXTRA_REQUEST_ID, request.requestId)
    putExtra(MmsSendContract.EXTRA_FILE_PATH, request.filePath)
    putExtra(MmsSendContract.EXTRA_MMS_ROW_ID, request.mmsRowId)
    putExtra(MmsSendContract.EXTRA_THREAD_ID, request.threadId)
    putExtra(MmsSendContract.EXTRA_ADDRESS, request.address)
    if (request.subscriptionId != null) putExtra(MmsSendContract.EXTRA_SUBSCRIPTION_ID, request.subscriptionId)
    putExtra(MmsSendContract.EXTRA_ATTEMPTS, request.attempts)
}
