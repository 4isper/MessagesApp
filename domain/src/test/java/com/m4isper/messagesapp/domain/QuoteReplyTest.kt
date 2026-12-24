package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.quotedReplyBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class QuoteReplyTest {
    @Test
    fun `reply without original text is sent as is`() {
        assertEquals("Привет", quotedReplyBody("", "Привет"))
        assertEquals("Привет", quotedReplyBody("   ", "Привет"))
    }

    @Test
    fun `blank reply is not decorated with a quote`() {
        assertEquals("", quotedReplyBody("Исходное", ""))
        assertEquals("  ", quotedReplyBody("Исходное", "  "))
    }

    @Test
    fun `quote prefixes every line and keeps the reply below`() {
        assertEquals(
            "> Первая\n> вторая\nОтвет",
            quotedReplyBody("Первая\nвторая", "Ответ"),
        )
    }

    @Test
    fun `long quote is clipped to the limit with ellipsis`() {
        val original = "а".repeat(30)
        assertEquals("> ${"а".repeat(10)}…\nОк", quotedReplyBody(original, "Ок", maxChars = 10))
    }

    @Test
    fun `quote trims surrounding whitespace of the original`() {
        assertEquals("> Текст\nОтвет", quotedReplyBody("  Текст  \n", "Ответ"))
    }
}
