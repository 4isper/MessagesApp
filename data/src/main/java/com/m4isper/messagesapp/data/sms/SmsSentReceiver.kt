package com.m4isper.messagesapp.data.sms

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.m4isper.messagesapp.data.retry.SharedPrefsAutoRetryStore
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.util.ignoreFailure

/** Результат отправки SMS от SmsManager: переводит outbox-строку в sent или failed. */
class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val messageUri = intent.getStringExtra(EXTRA_MESSAGE_URI)?.let(Uri::parse) ?: return
        val status = if (resultCode == Activity.RESULT_OK) MessageStatus.SENT else MessageStatus.FAILED
        val appContext = context.applicationContext
        try {
            SmsWriterDataSource(appContext).updateMessageStatus(messageUri, status)
        } catch (e: SecurityException) {
            Log.w(TAG, "Failed to update status of $messageUri", e)
        }
        if (status == MessageStatus.FAILED) {
            // Приложение само решит, показывать ли уведомление: открытый чат уже
            // показывает failed-пузырь и снекбар, фоновому нужен повод с «Retry».
            readFailedMessage(appContext, messageUri)?.let { details ->
                val broadcast =
                    Intent(ACTION_SMS_SEND_FAILED)
                        .setPackage(appContext.packageName)
                        .putExtra(EXTRA_THREAD_ID, details.threadId)
                        .putExtra(EXTRA_MESSAGE_ID, details.messageId)
                        .putExtra(EXTRA_ADDRESS, details.address)
                        .putExtra(EXTRA_BODY, details.body)
                appContext.sendBroadcast(broadcast)
            }
        } else {
            clearAutoRetryAttempts(appContext, messageUri)
        }
    }

    /** Успешная отправка обнуляет счётчик автоповтора для этой строки SMS. */
    private fun clearAutoRetryAttempts(
        context: Context,
        messageUri: Uri,
    ) {
        val id = runCatching { ContentUris.parseId(messageUri) }.getOrNull() ?: return
        ignoreFailure { SharedPrefsAutoRetryStore(context).clear(SharedPrefsAutoRetryStore.keyOf(id, isMms = false)) }
    }

    private fun readFailedMessage(
        context: Context,
        messageUri: Uri,
    ): FailedMessageDetails? =
        try {
            context.contentResolver
                .query(
                    messageUri,
                    arrayOf(SmsColumns.ID, SmsColumns.THREAD_ID, SmsColumns.ADDRESS, SmsColumns.BODY),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        FailedMessageDetails(
                            messageId = cursor.getLong(ID_COLUMN),
                            threadId = cursor.getLong(THREAD_ID_COLUMN),
                            address = cursor.getString(ADDRESS_COLUMN).orEmpty(),
                            body = cursor.getString(BODY_COLUMN).orEmpty(),
                        )
                    } else {
                        null
                    }
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "Failed to read failed message $messageUri", e)
            null
        }

    private data class FailedMessageDetails(
        val messageId: Long,
        val threadId: Long,
        val address: String,
        val body: String,
    )

    companion object {
        const val ACTION_SMS_SENT = "com.m4isper.messagesapp.action.SMS_SENT"
        const val ACTION_SMS_SEND_FAILED = "com.m4isper.messagesapp.action.SMS_SEND_FAILED"
        const val EXTRA_MESSAGE_URI = "com.m4isper.messagesapp.extra.MESSAGE_URI"
        const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.THREAD_ID"
        const val EXTRA_MESSAGE_ID = "com.m4isper.messagesapp.extra.MESSAGE_ID"
        const val EXTRA_ADDRESS = "com.m4isper.messagesapp.extra.ADDRESS"
        const val EXTRA_BODY = "com.m4isper.messagesapp.extra.BODY"
        const val EXTRA_IS_MMS = "com.m4isper.messagesapp.extra.IS_MMS"
        const val TAG = "SmsSentReceiver"
        private const val ID_COLUMN = 0
        private const val THREAD_ID_COLUMN = 1
        private const val ADDRESS_COLUMN = 2
        private const val BODY_COLUMN = 3
    }
}
