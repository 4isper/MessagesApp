package com.m4isper.messagesapp.presentation.incoming

import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.telephony.SmsManager
import android.util.Log

/**
 * Быстрый ответ по SMS из уведомлений и гарнитур (ACTION_RESPOND_VIA_MESSAGE).
 * Обязательный компонент для роли SMS-приложения по умолчанию.
 */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_RESPOND_VIA_MESSAGE) {
            val address =
                intent.data
                    ?.schemeSpecificPart
                    ?.substringBefore('?')
                    ?.let(Uri::decode)
                    ?.trim()
            val body = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (!address.isNullOrBlank() && body.isNotBlank()) {
                runCatching {
                    val smsManager =
                        getSystemService(SmsManager::class.java)
                            ?: error("SmsManager is unavailable")
                    val parts = smsManager.divideMessage(body)
                    if (parts.size <= 1) {
                        smsManager.sendTextMessage(address, null, body, null, null)
                    } else {
                        smsManager.sendMultipartTextMessage(address, null, parts, null, null)
                    }
                }.onFailure { Log.e(TAG, "Quick reply failed", it) }
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }

    private companion object {
        const val TAG = "HeadlessSmsSendService"

        /** TelephonyManager.ACTION_RESPOND_VIA_MESSAGE. */
        const val ACTION_RESPOND_VIA_MESSAGE = "android.intent.action.RESPOND_VIA_MESSAGE"
    }
}
