package com.m4isper.messagesapp.presentation.shortcuts

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.presentation.intent.ACTION_NEW_MESSAGE

/**
 * Плитка быстрых настроек «Новое сообщение»: открывает лист нового сообщения
 * поверх списка диалогов, при необходимости разблокировав экран.
 */
class NewMessageTileService : TileService() {
    override fun onClick() {
        unlockAndRun { openNewMessage() }
    }

    // До Android 14 у TileService нет перегрузки с PendingIntent: там нужен старый Intent.
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openNewMessage() {
        val intent = newMessageIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending =
                PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

/** Intent плитки: то же действие, что у статического ярлыка «Новое сообщение». */
internal fun newMessageIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = ACTION_NEW_MESSAGE
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
