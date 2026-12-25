package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.MessageSignature
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MessageSignatureTest {
    @Test
    fun `blank signature leaves body untouched`() {
        assertEquals("Привет", MessageSignature.apply("Привет", "   "))
    }

    @Test
    fun `signature is appended on its own line`() {
        assertEquals("Привет\n— Иван", MessageSignature.apply("Привет", " — Иван "))
    }

    @Test
    fun `signature already at the end is not duplicated`() {
        assertEquals("Привет\n— Иван", MessageSignature.apply("Привет\n— Иван", "— Иван"))
    }

    @Test
    fun `empty body becomes the signature for an attachment-only message`() {
        assertEquals("— Иван", MessageSignature.apply("", "— Иван"))
    }

    @Test
    fun `normalize trims and caps signature length`() {
        assertEquals("— Иван", MessageSignature.normalize("  — Иван  "))
        assertEquals(MessageSignature.MAX_LENGTH, MessageSignature.normalize("x".repeat(500)).length)
    }
}
