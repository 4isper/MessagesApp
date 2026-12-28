package com.m4isper.messagesapp.data.testing

import android.app.PendingIntent
import android.telephony.SmsManager
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowSmsManager

/**
 * Robolectric не поднимает телефонную подсистему, и настоящий SmsManager.divideMessage
 * падает на запросе подписки. Делим текст на части по 70 символов: тесту multipart
 * важны только число частей, совпадение с исходником и размеры списков интентов.
 */
@Implements(SmsManager::class)
class TestSmsManagerShadow : ShadowSmsManager() {
    @Implementation
    fun divideMessage(text: String): ArrayList<String> {
        val parts = ArrayList<String>()
        var index = 0
        while (index < text.length) {
            val end = minOf(index + PART_LENGTH, text.length)
            parts.add(text.substring(index, end))
            index = end
        }
        if (parts.isEmpty()) parts.add("")
        return parts
    }

    @Implementation
    override fun sendTextMessage(
        destinationAddress: String?,
        scAddress: String?,
        text: String?,
        sentIntent: PendingIntent?,
        deliveryIntent: PendingIntent?,
    ) {
        sendFailure?.let { throw it }
        super.sendTextMessage(destinationAddress, scAddress, text, sentIntent, deliveryIntent)
    }

    companion object {
        /** Если задано, sendTextMessage синхронно бросает это исключение (проверка отказа SmsManager). */
        var sendFailure: RuntimeException? = null

        private const val PART_LENGTH = 70
    }
}
