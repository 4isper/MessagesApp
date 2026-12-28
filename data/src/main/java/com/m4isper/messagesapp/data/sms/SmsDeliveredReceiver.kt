package com.m4isper.messagesapp.data.sms

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.m4isper.messagesapp.domain.model.DeliveryState

/**
 * Отчёт о доставке SMS от SmsManager: приходит отдельно от результата отправки
 * и сохраняет состояние доставки для пузыря сообщения.
 */
class SmsDeliveredReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val messageId = intent.getStringExtra(EXTRA_MESSAGE_ID)?.toLongOrNull() ?: return
        val delivery = if (resultCode == Activity.RESULT_OK) DeliveryState.DELIVERED else DeliveryState.FAILED
        writeDeliveryReport(context, messageId, delivery)
    }

    companion object {
        const val ACTION_SMS_DELIVERED = "com.m4isper.messagesapp.action.SMS_DELIVERED"
        const val EXTRA_MESSAGE_ID = "com.m4isper.messagesapp.extra.MESSAGE_ID"
    }
}
