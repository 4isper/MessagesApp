package com.m4isper.messagesapp.data.mms

import android.content.Context
import android.os.Build
import android.telephony.SmsManager

/** SmsManager выбранной SIM: без выбора — системный, иначе привязанный к подписке. */
internal fun smsManagerFor(
    context: Context,
    subscriptionId: Int?,
): SmsManager {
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
