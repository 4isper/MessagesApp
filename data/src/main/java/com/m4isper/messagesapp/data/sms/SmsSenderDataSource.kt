package com.m4isper.messagesapp.data.sms

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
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
 * появиться в переписке со статусом «отправляется»), затем уходит в SmsManager.
 * Итог приходит в [SmsSentReceiver], который обновляет строку провайдера.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SmsSenderDataSource(
    private val context: Context,
    private val writer: SmsWriterDataSource,
) : MessageSender {
    override suspend fun send(
        threadId: Long?,
        address: String,
        body: String,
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
            dispatch(outbox, address, body)
        }

    override suspend fun resend(message: Message): SendMessageResult =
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
            )
        }

    private fun dispatch(
        outbox: InsertedMessage,
        address: String,
        body: String,
    ): SendMessageResult =
        try {
            val smsManager =
                context.getSystemService(SmsManager::class.java)
                    ?: throw IllegalStateException("SmsManager is unavailable")
            val parts = smsManager.divideMessage(body)
            val sentIntent = sentIntentFor(outbox.messageUri)
            if (parts.size <= 1) {
                smsManager.sendTextMessage(address, null, body, sentIntent, null)
            } else {
                val sentIntents = ArrayList<PendingIntent>(parts.size)
                repeat(parts.size) { sentIntents.add(sentIntent) }
                smsManager.sendMultipartTextMessage(address, null, parts, sentIntents, null)
            }
            SendMessageResult.Queued(threadId = outbox.threadId)
        } catch (e: SecurityException) {
            Log.w(TAG, "SEND_SMS permission is missing", e)
            markFailed(outbox)
            SendMessageResult.Rejected(SendFailureReason.PERMISSION_DENIED)
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "SmsManager rejected the message", e)
            markFailed(outbox)
            SendMessageResult.Rejected(SendFailureReason.FAILED)
        } catch (e: IllegalStateException) {
            Log.e(TAG, "SmsManager is unavailable", e)
            markFailed(outbox)
            SendMessageResult.Rejected(SendFailureReason.FAILED)
        }

    private fun markFailed(outbox: InsertedMessage) {
        try {
            writer.updateMessageStatus(outbox.messageUri, MessageStatus.FAILED)
        } catch (e: SecurityException) {
            Log.w(TAG, "Failed to mark message ${outbox.messageUri} as failed", e)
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

    private companion object {
        const val TAG = "SmsSenderDataSource"
    }
}
