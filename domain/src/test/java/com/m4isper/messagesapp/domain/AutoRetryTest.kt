package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AutoRetry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AutoRetryTest {
    @Test
    fun `delays grow per attempt and run out after the third try`() {
        assertEquals(60_000L, AutoRetry.delayFor(1))
        assertEquals(5 * 60_000L, AutoRetry.delayFor(2))
        assertEquals(30 * 60_000L, AutoRetry.delayFor(3))
        assertEquals(0L, AutoRetry.delayFor(4))
        assertEquals(0L, AutoRetry.delayFor(0))
        assertEquals(AutoRetry.MAX_ATTEMPTS, AutoRetry.DELAYS_MILLIS.size)
    }

    @Test
    fun `message keys match the stable key format for sms and mms`() {
        assertEquals("sms-42", AutoRetry.messageKey(42L, isMms = false))
        assertEquals("mms-501", AutoRetry.messageKey(501L, isMms = true))
    }
}
