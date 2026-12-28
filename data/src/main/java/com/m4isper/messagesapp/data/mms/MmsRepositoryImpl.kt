package com.m4isper.messagesapp.data.mms

import android.content.Context
import android.telephony.SmsManager
import android.util.Log
import com.m4isper.messagesapp.domain.model.DeliveryState
import com.m4isper.messagesapp.domain.model.DownloadedMms
import com.m4isper.messagesapp.domain.model.MmsDownloadContract
import com.m4isper.messagesapp.domain.model.MmsNotification
import com.m4isper.messagesapp.domain.model.MmsReportKind
import com.m4isper.messagesapp.domain.repository.MmsRepository
import com.m4isper.messagesapp.domain.util.ignoreFailure
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Приём MMS: WAP-push → системная загрузка → разбор PDU → запись в провайдер.
 * Очередь незавершённых загрузок и временные PDU-файлы живут в приватном
 * хранилище приложения; при MMS_ERROR_RETRY запрос остаётся для повтора.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class MmsRepositoryImpl(
    private val context: Context,
    private val codec: MmsPduCodec,
    private val requests: SharedPrefsMmsRequestStore,
    private val persistence: MmsPersistenceDataSource,
    private val downloader: MmsDownloader,
    private val reports: SharedPrefsMmsReportStore,
) : MmsRepository {
    private val reportResolver = MmsReportResolver(context)

    override fun parseNotification(pdu: ByteArray): MmsNotification? = codec.parseNotification(pdu)

    override suspend fun startDownload(notification: MmsNotification): String? =
        withContext(Dispatchers.IO) {
            val existing =
                requests.findByLocation(notification.locationUrl)?.takeIf { pending ->
                    !isMmsRequestExpired(pending.expiresAtMillis)
                }
            if (existing != null) return@withContext existing.id
            val id = UUID.randomUUID().toString()
            val file = mmsFileFor(context, id)
            val request =
                PendingMmsRequest(
                    id = id,
                    locationUrl = notification.locationUrl,
                    transactionId = notification.transactionId,
                    from = notification.from,
                    subject = notification.subject,
                    expiresAtMillis = notification.expiresAtMillis,
                    subscriptionId = notification.subscriptionId,
                    filePath = file.absolutePath,
                    attempts = 1,
                )
            val valid = notification.locationUrl.isNotBlank() && !isMmsRequestExpired(request.expiresAtMillis)
            val started = valid && queueAndDispatch(request)
            if (!started) cleanup(context, id)
            if (started) id else null
        }

    override suspend fun retryDownload(requestId: String): Boolean =
        withContext(Dispatchers.IO) {
            val request = requests.get(requestId)
            val canRetry =
                request != null &&
                    request.attempts < MmsDownloadContract.MAX_DOWNLOAD_ATTEMPTS &&
                    !isMmsRequestExpired(request.expiresAtMillis)
            val next = if (canRetry) request.copy(attempts = request.attempts + 1) else null
            val started = next != null && queueAndDispatch(next)
            if (!started) cleanup(context, requestId)
            started
        }

    override suspend fun completeDownload(requestId: String): DownloadedMms? =
        withContext(Dispatchers.IO) {
            val request = requests.get(requestId)
            val result =
                request?.let { pending ->
                    val outcome =
                        runCatching {
                            val mms = readMmsPdu(pending.filePath)?.let(codec::parseRetrieved)
                            mms?.let { parsed ->
                                persistence.persist(
                                    mms = parsed,
                                    subscriptionId = pending.subscriptionId,
                                    fallbackFrom = pending.from,
                                    fallbackSubject = pending.subject,
                                )
                            }
                        }
                    outcome.onFailure { error -> Log.w(TAG, "Failed to process downloaded MMS", error) }
                    outcome.getOrNull()
                }
            if (request != null) cleanup(context, requestId)
            result
        }

    override suspend fun failDownload(
        requestId: String,
        errorCode: Int,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val request = requests.get(requestId)
            val retryable =
                request != null &&
                    errorCode == SmsManager.MMS_ERROR_RETRY &&
                    request.attempts < MmsDownloadContract.MAX_DOWNLOAD_ATTEMPTS &&
                    !isMmsRequestExpired(request.expiresAtMillis)
            if (!retryable) cleanup(context, requestId)
            retryable
        }

    override suspend fun handleReport(pdu: ByteArray): Boolean =
        withContext(Dispatchers.IO) {
            val report = codec.parseReport(pdu)
            val mmsId = report?.let { value -> reportResolver.findMmsId(value.messageId) }
            if (report != null && mmsId != null) {
                reports.record(mmsId, report.kind.toDeliveryState())
                true
            } else {
                false
            }
        }

    /** Кладёт запрос в очередь, готовит пустой файл и просит системный MmsService о загрузке. */
    private fun queueAndDispatch(request: PendingMmsRequest): Boolean {
        val outcome =
            runCatching {
                val file = File(request.filePath)
                prepareMmsFile(file)
                requests.put(request)
                val started = downloader.download(request.locationUrl, file, request.subscriptionId, request.id)
                if (!started) throw IllegalStateException("System MMS download was not started")
            }
        outcome.onFailure { error -> Log.w(TAG, "Failed to start MMS download", error) }
        return outcome.isSuccess
    }

    private fun cleanup(
        context: Context,
        requestId: String,
    ) {
        requests.remove(requestId)
        ignoreFailure { mmsFileFor(context, requestId).delete() }
    }

    private companion object {
        const val TAG = "MmsRepository"
    }
}

private fun MmsReportKind.toDeliveryState(): DeliveryState =
    if (this == MmsReportKind.READ) DeliveryState.READ else DeliveryState.DELIVERED
