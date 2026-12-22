package com.m4isper.messagesapp.data.mms

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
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
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.$MMS_FILES_SUFFIX", file)
                val resultIntent =
                    Intent(MmsDownloadContract.ACTION_RESULT)
                        .setPackage(context.packageName)
                        .putExtra(MmsDownloadContract.EXTRA_REQUEST_ID, requestId)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                val pendingIntent = PendingIntent.getBroadcast(context, requestId.hashCode(), resultIntent, flags)
                smsManagerFor(subscriptionId)
                    .downloadMultimediaMessage(context.applicationContext, locationUrl, uri, null, pendingIntent)
            }
        outcome.onFailure { error -> Log.w(TAG, "MMS download request failed to start", error) }
        return outcome.isSuccess
    }

    private fun smsManagerFor(subscriptionId: Int?): SmsManager {
        val base =
            context.getSystemService(SmsManager::class.java)
                ?: throw IllegalStateException("SmsManager unavailable")
        if (subscriptionId == null) return base
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            base.createForSubscriptionId(subscriptionId)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
        }
    }

    internal companion object {
        const val MMS_FILES_SUFFIX = "mmsfiles"
        private const val TAG = "MmsDownloader"
    }
}
