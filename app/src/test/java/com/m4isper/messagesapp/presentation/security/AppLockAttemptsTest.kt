package com.m4isper.messagesapp.presentation.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class AppLockAttemptsTest {
    private var nowNanos = 0L
    private val attempts = AppLockAttempts(clockNanos = { nowNanos })

    private fun fail(times: Int) = repeat(times) { attempts.registerFailure() }

    @Test
    fun `frozen clock keeps the pause at thirty seconds after five failures`() {
        val frozen = AppLockAttempts(clockNanos = { 0L })
        repeat(5) { frozen.registerFailure() }
        org.junit.Assert.assertEquals(30_000L, frozen.remaining().toMillis())
    }

    @Test
    fun `four failures do not lock the pad`() {
        fail(4)

        assertEquals(Duration.ZERO, attempts.remaining())
    }

    @Test
    fun `fifth failure locks for thirty seconds and the next doubles the pause`() {
        fail(5)
        assertEquals(Duration.ofSeconds(30), attempts.remaining())

        attempts.registerFailure()
        assertEquals(Duration.ofSeconds(60), attempts.remaining())
    }

    @Test
    fun `pause is capped at fifteen minutes`() {
        fail(15)

        assertEquals(Duration.ofMinutes(15), attempts.remaining())
    }

    @Test
    fun `pause expires with the clock`() {
        fail(5)
        nowNanos += Duration.ofSeconds(30).toNanos()

        assertEquals(Duration.ZERO, attempts.remaining())
    }

    @Test
    fun `success resets failures and the pause`() {
        fail(5)
        attempts.registerSuccess()

        assertEquals(Duration.ZERO, attempts.remaining())
        fail(4)
        assertTrue(attempts.remaining() == Duration.ZERO)
    }

    @Test
    fun `seconds left round up so the countdown never shows zero early`() {
        assertEquals(30, lockoutSecondsLeft(Duration.ofMillis(29_001)))
        assertEquals(1, lockoutSecondsLeft(Duration.ofMillis(1)))
        assertEquals(0, lockoutSecondsLeft(Duration.ZERO))
    }
}
