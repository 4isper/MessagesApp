package com.m4isper.messagesapp.presentation.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Системные настройки уведомлений приложения: канал, звук, вибрация и DND. */
internal fun openNotificationSettings(context: Context) {
    val intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    context.startActivity(intent)
}

/** Системный экран «Пузыри» для приложения; на старых прошивках — общие настройки уведомлений. */
internal fun openBubbleSettings(context: Context) {
    val intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_BUBBLE_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    runCatching { context.startActivity(intent) }
        .onFailure { openNotificationSettings(context) }
}
