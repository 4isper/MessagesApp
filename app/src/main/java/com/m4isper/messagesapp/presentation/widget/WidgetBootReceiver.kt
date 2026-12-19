package com.m4isper.messagesapp.presentation.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * JobScheduler не переживает перезагрузку вместе с content-trigger'ами:
 * после старта системы ставим задачу слежения за SMS-провайдером заново.
 */
class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent?,
    ) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        WidgetContentTriggers.schedule(context.applicationContext)
    }
}
