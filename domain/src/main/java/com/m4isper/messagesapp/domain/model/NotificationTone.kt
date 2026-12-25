package com.m4isper.messagesapp.domain.model

/** Итоговый звук и вибрация уведомления о входящем сообщении. */
data class NotificationTone(
    val soundUri: String?,
    val vibrate: Boolean,
)

/**
 * Приоритет настроек уведомления: свой звук чата важнее звука SIM, а выключенная
 * вибрация чата или SIM выключает её в любом случае. Без SIM-подписки остаются
 * только настройки чата и системные значения по умолчанию.
 */
fun notificationToneFor(
    settings: AppSettings,
    subscriptionId: Int?,
    chatSoundUri: String?,
    chatVibrationOff: Boolean,
): NotificationTone =
    NotificationTone(
        soundUri = chatSoundUri ?: subscriptionId?.let(settings.simSoundUris::get),
        vibrate = !chatVibrationOff && (subscriptionId == null || subscriptionId !in settings.simVibrationOff),
    )
