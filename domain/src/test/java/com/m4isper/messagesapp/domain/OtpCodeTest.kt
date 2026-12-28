package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.extractOtpCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OtpCodeTest {
    @Test
    fun `recognizes russian code wording`() {
        assertEquals("1234", extractOtpCode("Ваш код: 1234. Никому не сообщайте."))
        assertEquals("567890", extractOtpCode("Код подтверждения 567890"))
        assertEquals("4321", extractOtpCode("4321 — ваш код входа"))
    }

    @Test
    fun `recognizes english code wording`() {
        assertEquals("123456", extractOtpCode("Your code is 123456"))
        assertEquals("0000", extractOtpCode("OTP: 0000"))
        assertEquals("13579", extractOtpCode("verification code 13579"))
    }

    @Test
    fun `prefers code closest to the keyword`() {
        assertEquals("5678", extractOtpCode("Встреча в 2026 году, код 5678"))
    }

    @Test
    fun `ignores numbers without code wording and short digits`() {
        assertNull(extractOtpCode("Ваш заказ 123456 готов"))
        assertNull(extractOtpCode("Код: 12"))
        assertNull(extractOtpCode("Просто сообщение"))
        assertNull(extractOtpCode(""))
    }
}
