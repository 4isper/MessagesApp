package com.m4isper.messagesapp.data.mms

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import com.m4isper.messagesapp.domain.model.MmsSendContract
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.File

/** Передача собранного PDU системному MmsService; интерфейс отделяет SmsManager от отправки. */
interface MmsDispatcher {
    fun dispatch(
        file: File,
        request: MmsSendRequest,
    ): Boolean
}

/**
 * Отправка MMS через системный `MmsService` (SmsManager.sendMultimediaMessage):
 * телефонный процесс читает PDU по FileProvider-URI, шлёт его на MMSC по MMS APN
 * и возвращает результат в PendingIntent; сеть приложению по-прежнему не нужна.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SmsManagerMmsDispatcher(
    private val context: Context,
) : MmsDispatcher {
    override fun dispatch(
        file: File,
        request: MmsSendRequest,
    ): Boolean {
        val outcome =
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.$MMS_FILE_PROVIDER_SUFFIX", file)
                val resultIntent =
                    Intent(MmsSendContract.ACTION_RESULT)
                        .setPackage(context.packageName)
                        .apply { request.putInto(this) }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                val pendingIntent =
                    PendingIntent.getBroadcast(context, request.requestId.hashCode(), resultIntent, flags)
                smsManagerFor(context, request.subscriptionId)
                    .sendMultimediaMessage(context.applicationContext, uri, null, null, pendingIntent)
            }
        outcome.onFailure { error -> Log.w(TAG, "MMS send request failed to start", error) }
        return outcome.isSuccess
    }

    private companion object {
        const val TAG = "MmsDispatcher"
    }
}
