package com.m4isper.messagesapp.domain.model

import java.time.ZoneId

/** Правила автоответа на входящие SMS и MMS: окно, антипетли и лимиты. */
object AutoReply {
    const val MAX_TEXT_LENGTH = 500
    const val MIN_INTERVAL_MILLIS = 6L * 60L * 60L * 1000L
    const val DAILY_LIMIT = 20
    const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    fun normalizeText(text: String): String = text.trim().take(MAX_TEXT_LENGTH)

    /**
     * Окно расписания в минутах от полуночи; одинаковые начало и окончание —
     * круглосуточно. Ночные окна поддерживаются как у тихих часов.
     */
    fun isWindowActive(
        startMinutes: Int,
        endMinutes: Int,
        nowMillis: Long,
        zone: ZoneId,
    ): Boolean {
        val start = QuietHours.normalizeMinutes(startMinutes)
        val end = QuietHours.normalizeMinutes(endMinutes)
        return start == end || QuietHours.isQuiet(nowMillis, enabled = true, start, end, zone)
    }
}

/** Включён ли автоответ и попадает ли текущий момент в его окно. */
fun AppSettings.isAutoReplyActive(
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Boolean =
    autoReplyEnabled &&
        autoReplyText.isNotBlank() &&
        AutoReply.isWindowActive(autoReplyStartMinutes, autoReplyEndMinutes, nowMillis, zone)
