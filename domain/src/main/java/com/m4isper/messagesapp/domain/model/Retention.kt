package com.m4isper.messagesapp.domain.model

import com.m4isper.messagesapp.domain.conversations.extractOtpCode

/** Срок хранения сообщений и автоудаление кодов подтверждения. */
object Retention {
    const val OFF = 0
    const val OTP_TTL_MILLIS = 24L * 60L * 60L * 1000L

    /** Допустимые сроки хранения в днях; 0 — хранить бессрочно. */
    val DAY_OPTIONS: List<Int> = listOf(OFF, 30, 90, 365)

    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    fun isValidDays(days: Int): Boolean = days in DAY_OPTIONS

    /** Неизвестное значение из старой версии или ручной правки откатывается к «бессрочно». */
    fun normalizeDays(days: Int): Int = days.takeIf(::isValidDays) ?: OFF

    /**
     * Пора ли удалить сообщение: истёк срок хранения или это входящий код
     * подтверждения старше суток при включённом автоудалении кодов.
     */
    fun shouldDelete(
        message: Message,
        nowMillis: Long,
        retentionDays: Int,
        autoDeleteOtp: Boolean,
    ): Boolean {
        val ageMillis = nowMillis - message.timestampMillis
        val expiredByAge = retentionDays > 0 && ageMillis > retentionDays * MILLIS_PER_DAY
        val expiredCode =
            autoDeleteOtp &&
                !message.isOutgoing &&
                extractOtpCode(message.body) != null &&
                ageMillis > OTP_TTL_MILLIS
        return expiredByAge || expiredCode
    }
}
