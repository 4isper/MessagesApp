package com.m4isper.messagesapp.presentation.common.notifications

import android.content.Context
import androidx.core.app.NotificationCompat

/**
 * Вешает аватар контакта крупной иконкой обычному уведомлению (не MessagingStyle):
 * карточка получает лицо собеседника вместо безликой иконки приложения.
 */
fun NotificationCompat.Builder.withContactAvatar(
    context: Context,
    address: String,
    label: String,
): NotificationCompat.Builder =
    apply {
        ContactAvatars.forAddress(context, address, label)?.plain?.let { icon -> setLargeIcon(icon.toIcon(context)) }
    }
