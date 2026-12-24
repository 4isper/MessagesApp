package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.Retention
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RetentionPolicyTest {
    private val now = 1_000L * Retention.OTP_TTL_MILLIS * 100L

    private fun message(
        body: String,
        ageMillis: Long,
        outgoing: Boolean = false,
    ): Message =
        Message(
            id = 1L,
            threadId = 7L,
            address = "+79990001122",
            body = body,
            timestampMillis = now - ageMillis,
            direction = if (outgoing) MessageDirection.OUTGOING else MessageDirection.INCOMING,
            status = if (outgoing) MessageStatus.SENT else MessageStatus.RECEIVED,
            isRead = true,
        )

    @Test
    fun `retention off keeps old messages`() {
        val old = message("Привет", ageMillis = 400L * DAY)
        assertFalse(Retention.shouldDelete(old, now, retentionDays = Retention.OFF, autoDeleteOtp = false))
    }

    @Test
    fun `retention removes messages older than the chosen period`() {
        val expired = message("Старое", ageMillis = 31L * DAY)
        val fresh = message("Свежее", ageMillis = 29L * DAY)
        assertTrue(Retention.shouldDelete(expired, now, retentionDays = 30, autoDeleteOtp = false))
        assertFalse(Retention.shouldDelete(fresh, now, retentionDays = 30, autoDeleteOtp = false))
    }

    @Test
    fun `otp cleanup removes only incoming codes older than a day`() {
        val oldOtp = message("Ваш код подтверждения 4321", ageMillis = 25L * HOUR)
        val freshOtp = message("Код 4321", ageMillis = 23L * HOUR)
        val oldText = message("Обычное сообщение", ageMillis = 25L * HOUR)
        val oldOutgoingOtp = message("Код 4321", ageMillis = 25L * HOUR, outgoing = true)

        assertTrue(Retention.shouldDelete(oldOtp, now, retentionDays = Retention.OFF, autoDeleteOtp = true))
        assertFalse(Retention.shouldDelete(freshOtp, now, retentionDays = Retention.OFF, autoDeleteOtp = true))
        assertFalse(Retention.shouldDelete(oldText, now, retentionDays = Retention.OFF, autoDeleteOtp = true))
        assertFalse(Retention.shouldDelete(oldOutgoingOtp, now, retentionDays = Retention.OFF, autoDeleteOtp = true))
        assertFalse(Retention.shouldDelete(oldOtp, now, retentionDays = Retention.OFF, autoDeleteOtp = false))
    }

    @Test
    fun `days option validation falls back to off`() {
        assertTrue(Retention.isValidDays(30))
        assertFalse(Retention.isValidDays(15))
        org.junit.jupiter.api.Assertions
            .assertEquals(Retention.OFF, Retention.normalizeDays(15))
        org.junit.jupiter.api.Assertions
            .assertEquals(90, Retention.normalizeDays(90))
    }

    private companion object {
        const val HOUR = 60L * 60L * 1000L
        const val DAY = 24L * HOUR
    }
}
