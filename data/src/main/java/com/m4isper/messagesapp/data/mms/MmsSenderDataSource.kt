package com.m4isper.messagesapp.data.mms

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import android.telephony.SmsManager
import android.util.Log
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsSendContract
import com.m4isper.messagesapp.domain.model.MmsSendOutcome
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import com.m4isper.messagesapp.domain.model.OutgoingMms
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MmsSender
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Отправка MMS: собирает M-Send.req, кладёт строку outbox с частями в провайдер
 * (переписка сразу показывает «отправляется») и отдаёт PDU системному MmsService.
 * По итогу строка outbox заменяется системной Sent или помечается Failed;
 * при MMS_ERROR_RETRY запрос остаётся для повтора будильником.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class MmsSenderDataSource(
    private val context: Context,
    private val composer: MmsOutgoingComposer,
    private val dispatcher: MmsDispatcher,
) : MmsSender {
    private val store = MmsOutboxStore(context)
    private val outgoingReader = MmsOutgoingReader(context)

    override suspend fun send(
        threadId: Long?,
        addresses: List<String>,
        body: String,
        subject: String,
        attachments: List<MmsAttachmentDraft>,
        subscriptionId: Int?,
    ): SendMessageResult =
        withContext(Dispatchers.IO) {
            val requestId = UUID.randomUUID().toString()
            val recipients = addresses.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val title = subject.trim()
            val draft = OutgoingMms(addresses = recipients, body = body, subject = title, attachments = attachments)
            val composed = composer.compose(draft, transactionIdOf(requestId), currentEpochSeconds())
            val resolvedThread = threadId?.takeIf { it > 0 } ?: store.threadIdFor(recipients)
            when {
                composed == null || resolvedThread == null -> SendMessageResult.Rejected(SendFailureReason.FAILED)
                else -> startSend(composed, resolvedThread, requestId, recipients, title, subscriptionId)
            }
        }

    private fun startSend(
        composed: ComposedMms,
        threadId: Long,
        requestId: String,
        addresses: List<String>,
        subject: String,
        subscriptionId: Int?,
    ): SendMessageResult {
        val primary = addresses.firstOrNull().orEmpty()
        val inserted = runCatching { store.insertOutbox(composed, threadId, addresses, subject, subscriptionId) }
        val mmsId = inserted.getOrNull()
        val file = mmsOutgoingFileFor(context, requestId)
        return when {
            inserted.isFailure -> rejectedFor(inserted.exceptionOrNull())
            mmsId == null -> SendMessageResult.Rejected(SendFailureReason.FAILED)
            !writeMmsPduFile(file, composed.pdu) -> {
                store.deleteRow(mmsId)
                SendMessageResult.Rejected(SendFailureReason.FAILED)
            }
            else -> {
                val request =
                    MmsSendRequest(
                        requestId = requestId,
                        filePath = file.absolutePath,
                        mmsRowId = mmsId,
                        threadId = threadId,
                        address = primary,
                        subscriptionId = subscriptionId,
                        attempts = 1,
                    )
                dispatchNew(request, file)
            }
        }
    }

    private fun dispatchNew(
        request: MmsSendRequest,
        file: File,
    ): SendMessageResult {
        val started = runCatching { dispatcher.dispatch(file, request) }.getOrDefault(false)
        if (!started) {
            store.deleteRow(request.mmsRowId)
            deleteMmsFile(file.absolutePath)
        }
        return if (started) {
            SendMessageResult.Queued(threadId = request.threadId)
        } else {
            SendMessageResult.Rejected(SendFailureReason.FAILED)
        }
    }

    private fun rejectedFor(error: Throwable?): SendMessageResult.Rejected {
        if (error is SecurityException) {
            Log.w(TAG, "MMS outbox insert is not allowed: not the default SMS app", error)
            return SendMessageResult.Rejected(SendFailureReason.NOT_DEFAULT_SMS_APP)
        }
        Log.e(TAG, "MMS outbox insert failed", error)
        return SendMessageResult.Rejected(SendFailureReason.FAILED)
    }

    override suspend fun resend(
        message: Message,
        subscriptionId: Int?,
    ): SendMessageResult =
        withContext(Dispatchers.IO) {
            val outgoing = if (message.isMms) outgoingReader.read(message.id, message.address) else null
            if (outgoing == null) {
                SendMessageResult.Rejected(SendFailureReason.FAILED)
            } else {
                startResend(message, outgoing, subscriptionId)
            }
        }

    private fun startResend(
        message: Message,
        outgoing: OutgoingMms,
        subscriptionId: Int?,
    ): SendMessageResult {
        val requestId = UUID.randomUUID().toString()
        val composed = composer.compose(outgoing, transactionIdOf(requestId), currentEpochSeconds())
        val reset =
            composed != null &&
                store.updateBox(message.id, Telephony.Mms.MESSAGE_BOX_OUTBOX) > 0
        val file = mmsOutgoingFileFor(context, requestId)
        return when {
            !reset -> SendMessageResult.Rejected(SendFailureReason.FAILED)
            !writeMmsPduFile(file, requireNotNull(composed).pdu) -> {
                store.updateBox(message.id, Telephony.Mms.MESSAGE_BOX_FAILED)
                SendMessageResult.Rejected(SendFailureReason.FAILED)
            }
            else -> dispatchResend(message, file, requestId, subscriptionId)
        }
    }

    private fun dispatchResend(
        message: Message,
        file: File,
        requestId: String,
        subscriptionId: Int?,
    ): SendMessageResult {
        val request =
            MmsSendRequest(
                requestId = requestId,
                filePath = file.absolutePath,
                mmsRowId = message.id,
                threadId = message.threadId,
                address = message.address,
                subscriptionId = subscriptionId,
                attempts = 1,
            )
        val started = runCatching { dispatcher.dispatch(file, request) }.getOrDefault(false)
        if (!started) {
            store.updateBox(message.id, Telephony.Mms.MESSAGE_BOX_FAILED)
            deleteMmsFile(file.absolutePath)
        }
        return if (started) {
            SendMessageResult.Queued(threadId = message.threadId)
        } else {
            SendMessageResult.Rejected(SendFailureReason.FAILED)
        }
    }

    override suspend fun completeSend(
        request: MmsSendRequest,
        resultCode: Int,
        systemRowUri: String?,
    ): MmsSendOutcome =
        withContext(Dispatchers.IO) {
            val systemId = parseMmsRowId(systemRowUri)?.takeIf { it != request.mmsRowId }
            val systemBox = systemId?.let(store::readBox)
            val delivered =
                resultCode == Activity.RESULT_OK &&
                    (systemBox == null || systemBox == Telephony.Mms.MESSAGE_BOX_SENT)
            if (delivered) finishSent(request, systemId, systemBox) else finishFailed(request, systemId, resultCode)
        }

    private fun finishSent(
        request: MmsSendRequest,
        systemId: Long?,
        systemBox: Int?,
    ): MmsSendOutcome {
        if (systemBox == null) {
            // Система не сохранила свою строку — наша outbox-строка сама становится Sent.
            store.updateBox(request.mmsRowId, Telephony.Mms.MESSAGE_BOX_SENT)
        } else if (systemId != null) {
            store.deleteRow(request.mmsRowId)
        }
        deleteMmsFile(request.filePath)
        return MmsSendOutcome.SENT
    }

    private fun finishFailed(
        request: MmsSendRequest,
        systemId: Long?,
        resultCode: Int,
    ): MmsSendOutcome {
        if (systemId != null) store.deleteRow(systemId)
        val retryable =
            resultCode == SmsManager.MMS_ERROR_RETRY &&
                request.attempts < MmsSendContract.MAX_SEND_ATTEMPTS
        if (retryable) return MmsSendOutcome.RETRY
        store.updateBox(request.mmsRowId, Telephony.Mms.MESSAGE_BOX_FAILED)
        deleteMmsFile(request.filePath)
        return MmsSendOutcome.FAILED
    }

    override suspend fun dispatch(request: MmsSendRequest): Boolean =
        withContext(Dispatchers.IO) {
            val file = File(request.filePath)
            val box = store.readBox(request.mmsRowId)
            val started =
                box == Telephony.Mms.MESSAGE_BOX_OUTBOX &&
                    file.exists() &&
                    runCatching { dispatcher.dispatch(file, request) }.getOrDefault(false)
            if (!started) {
                if (box == Telephony.Mms.MESSAGE_BOX_OUTBOX) {
                    store.updateBox(request.mmsRowId, Telephony.Mms.MESSAGE_BOX_FAILED)
                }
                deleteMmsFile(file.absolutePath)
            }
            started
        }

    private companion object {
        const val TAG = "MmsSender"
    }
}

private fun transactionIdOf(requestId: String): String = "T" + requestId.replace("-", "").take(TRANSACTION_ID_LENGTH)

private fun parseMmsRowId(uri: String?): Long? =
    uri
        ?.let { value -> runCatching { ContentUris.parseId(Uri.parse(value)) }.getOrNull() }
        ?.takeIf { it > 0 }

private const val TRANSACTION_ID_LENGTH = 24
