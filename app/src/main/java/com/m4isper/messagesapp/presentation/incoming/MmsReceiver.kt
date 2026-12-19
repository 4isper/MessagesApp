package com.m4isper.messagesapp.presentation.incoming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Приёмник WAP push для входящих MMS. Обязателен в манифесте, чтобы система
 * могла назначить приложение SMS-приложением по умолчанию; разбор и загрузка
 * MMS через MMS-сеть — следующий этап.
 */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        Log.d(TAG, "MMS push received (${intent.action}); download is not implemented yet")
    }

    private companion object {
        const val TAG = "MmsReceiver"
    }
}
