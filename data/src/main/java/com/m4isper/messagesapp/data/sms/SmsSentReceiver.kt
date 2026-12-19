package com.m4isper.messagesapp.data.sms

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.m4isper.messagesapp.domain.model.MessageStatus

/** Результат отправки SMS от SmsManager: переводит outbox-строку в sent или failed. */
class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val messageUri = intent.getStringExtra(EXTRA_MESSAGE_URI)?.let(Uri::parse) ?: return
        val status = if (resultCode == Activity.RESULT_OK) MessageStatus.SENT else MessageStatus.FAILED
        try {
            SmsWriterDataSource(context.applicationContext).updateMessageStatus(messageUri, status)
        } catch (e: SecurityException) {
            Log.w(TAG, "Failed to update status of $messageUri", e)
        }
    }

    companion object {
        const val ACTION_SMS_SENT = "com.m4isper.messagesapp.action.SMS_SENT"
        const val EXTRA_MESSAGE_URI = "com.m4isper.messagesapp.extra.MESSAGE_URI"
        const val TAG = "SmsSentReceiver"
    }
}
