package com.m4isper.messagesapp.data.mms

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import com.m4isper.messagesapp.domain.model.MmsDownloadContract
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.File

/** Запуск системной загрузки MMS; интерфейс отделяет вызов SmsManager от репозитория. */
interface MmsDownloader {
    fun download(
        locationUrl: String,
        file: File,
        subscriptionId: Int?,
        requestId: String,
    ): Boolean
}

/**
 * Загрузка идёт через системный `MmsService` (SmsManager.downloadMultimediaMessage):
 * сеть, MMS-APN и HTTP к MMSC открывает телефонный процесс, а приложению
 * достаточно RECEIVE_MMS и FileProvider-URI для записи PDU.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SmsManagerMmsDownloader(
    private val context: Context,
) : MmsDownloader {
    override fun download(
        locationUrl: String,
        file: File,
        subscriptionId: Int?,
        requestId: String,
    ): Boolean {
        if (locationUrl.isBlank()) return false
        val outcome =
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.$MMS_FILE_PROVIDER_SUFFIX", file)
                val resultIntent =
                    Intent(MmsDownloadContract.ACTION_RESULT)
                        .setPackage(context.packageName)
                        .putExtra(MmsDownloadContract.EXTRA_REQUEST_ID, requestId)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                val pendingIntent = PendingIntent.getBroadcast(context, requestId.hashCode(), resultIntent, flags)
                smsManagerFor(context, subscriptionId)
                    .downloadMultimediaMessage(context.applicationContext, locationUrl, uri, null, pendingIntent)
            }
        outcome.onFailure { error -> Log.w(TAG, "MMS download request failed to start", error) }
        return outcome.isSuccess
    }

    private companion object {
        const val TAG = "MmsDownloader"
    }
}
