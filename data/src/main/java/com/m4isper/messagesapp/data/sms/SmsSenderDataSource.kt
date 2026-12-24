package com.m4isper.messagesapp.data.sms

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MessageSender
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Отправка SMS: сообщение сначала ложится в outbox провайдера (чтобы сразу
 * появиться в переписке со статусом «отправляется»), затем уходит в SmsManager
 * выбранной SIM. Итог отправки приходит в [SmsSentReceiver], отчёт о доставке —
 * в [SmsDeliveredReceiver].
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SmsSenderDataSource(
    private val context: Context,
    private val writer: SmsWriterDataSource,
    private val deliveryStore: SharedPrefsDeliveryStore,
) : MessageSender {
    override suspend fun send(
        threadId: Long?,
        address: String,
        body: String,
        subscriptionId: Int?,
    ): SendMessageResult =
        withContext(Dispatchers.IO) {
            val outbox =
                try {
                    writer.insertOutbox(threadId, address, body)
                } catch (e: SecurityException) {
                    Log.w(TAG, "Outbox insert is not allowed: not the default SMS app", e)
                    return@withContext SendMessageResult.Rejected(SendFailureReason.NOT_DEFAULT_SMS_APP)
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "SMS provider returned no outbox row", e)
                    return@withContext SendMessageResult.Rejected(SendFailureReason.FAILED)
                }
            dispatch(outbox, address, body, subscriptionId)
        }

    override suspend fun resend(
        message: Message,
        subscriptionId: Int?,
    ): SendMessageResult =
        withContext(Dispatchers.IO) {
            val uri =
                try {
                    writer.markOutbox(message.id)
                } catch (e: SecurityException) {
                    Log.w(TAG, "Outbox reset is not allowed: not the default SMS app", e)
                    return@withContext SendMessageResult.Rejected(SendFailureReason.NOT_DEFAULT_SMS_APP)
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "Failed message ${message.id} is missing in the SMS provider", e)
                    return@withContext SendMessageResult.Rejected(SendFailureReason.FAILED)
                }
            dispatch(
                outbox = InsertedMessage(messageUri = uri, threadId = message.threadId),
                address = message.address,
                body = message.body,
                subscriptionId = subscriptionId,
                restoreOnReject = true,
            )
        }

    private fun dispatch(
        outbox: InsertedMessage,
        address: String,
        body: String,
        subscriptionId: Int?,
        restoreOnReject: Boolean = false,
    ): SendMessageResult =
        try {
            val smsManager = smsManagerFor(subscriptionId)
            val messageId = ContentUris.parseId(outbox.messageUri)
            // Повторная отправка могла унаследовать старый отчёт — начинаем заново.
            deliveryStore.clear(messageId)
            val parts = smsManager.divideMessage(body)
            val sentIntent = sentIntentFor(outbox.messageUri)
            val deliveryIntent = deliveryIntentFor(messageId)
            if (parts.size <= 1) {
                smsManager.sendTextMessage(address, null, body, sentIntent, deliveryIntent)
            } else {
                val sentIntents = ArrayList<PendingIntent>(parts.size)
                val deliveryIntents = ArrayList<PendingIntent>(parts.size)
                repeat(parts.size) {
                    sentIntents.add(sentIntent)
                    deliveryIntents.add(deliveryIntent)
                }
                smsManager.sendMultipartTextMessage(address, null, parts, sentIntents, deliveryIntents)
            }
            SendMessageResult.Queued(threadId = outbox.threadId)
        } catch (e: SecurityException) {
            Log.w(TAG, "SEND_SMS permission is missing", e)
            rejectOutbox(outbox, restoreOnReject)
            SendMessageResult.Rejected(SendFailureReason.PERMISSION_DENIED)
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "SmsManager rejected the message", e)
            rejectOutbox(outbox, restoreOnReject)
            SendMessageResult.Rejected(SendFailureReason.FAILED)
        } catch (e: IllegalStateException) {
            Log.e(TAG, "SmsManager is unavailable", e)
            rejectOutbox(outbox, restoreOnReject)
            SendMessageResult.Rejected(SendFailureReason.FAILED)
        }

    private fun smsManagerFor(subscriptionId: Int?): SmsManager {
        val base =
            context.getSystemService(SmsManager::class.java)
                ?: throw IllegalStateException("SmsManager is unavailable")
        if (subscriptionId == null) return base
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            base.createForSubscriptionId(subscriptionId)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
        }
    }

    /**
     * Синхронный отказ SmsManager. Для нового сообщения outbox-строку убираем,
     * чтобы текст остался одним черновиком; для повтора уже упавшего сообщения
     * возвращаем строку в failed, чтобы не потерять его и вложения/историю.
     */
    private fun rejectOutbox(
        outbox: InsertedMessage,
        restoreOnReject: Boolean,
    ) {
        if (restoreOnReject) {
            runCatching { writer.updateMessageStatus(outbox.messageUri, MessageStatus.FAILED) }
                .onFailure { error -> Log.w(TAG, "Failed to restore rejected message ${outbox.messageUri}", error) }
        } else {
            discardOutbox(outbox)
        }
    }

    /**
     * Убирает outbox-строку нового сообщения, которое SmsManager синхронно
     * отклонил: текст остаётся одним черновиком в поле ввода, без failed-пузыря.
     */
    private fun discardOutbox(outbox: InsertedMessage) {
        try {
            writer.deleteMessage(ContentUris.parseId(outbox.messageUri), isMms = false)
        } catch (e: SecurityException) {
            Log.w(TAG, "Failed to remove rejected outbox ${outbox.messageUri}", e)
        }
    }

    private fun sentIntentFor(messageUri: Uri): PendingIntent {
        val requestCode = ContentUris.parseId(messageUri).toInt()
        val intent =
            Intent(context, SmsSentReceiver::class.java)
                .setAction(SmsSentReceiver.ACTION_SMS_SENT)
                .putExtra(SmsSentReceiver.EXTRA_MESSAGE_URI, messageUri.toString())
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun deliveryIntentFor(messageId: Long): PendingIntent {
        val requestCode = messageId.toInt() + DELIVERY_REQUEST_OFFSET
        val intent =
            Intent(context, SmsDeliveredReceiver::class.java)
                .setAction(SmsDeliveredReceiver.ACTION_SMS_DELIVERED)
                .putExtra(SmsDeliveredReceiver.EXTRA_MESSAGE_ID, messageId.toString())
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val TAG = "SmsSenderDataSource"
        const val DELIVERY_REQUEST_OFFSET = 100_000
    }
}
