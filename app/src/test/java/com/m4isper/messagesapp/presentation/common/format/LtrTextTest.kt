package com.m4isper.messagesapp.presentation.common.format

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LtrTextTest {
    @Test
    fun `phone number is isolated as left to right text`() {
        val isolated = "+79990001122".displayLabel()

        assertEquals("\u2066+79990001122\u2069", isolated)
    }

    @Test
    fun `contact names stay untouched`() {
        assertEquals("Иван", "Иван".displayLabel())
        assertEquals("Иван 2", "Иван 2".displayLabel())
        assertEquals("", "".displayLabel())
    }

    @Test
    fun `every number in a group title is isolated separately`() {
        assertEquals(
            "\u2066+79990001122\u2069, \u2066+79990002233\u2069",
            "+79990001122, +79990002233".displayLabel(),
        )
        assertEquals("Анна, \u2066900\u2069", "Анна, 900".displayLabel())
    }

    @Test
    fun `ltr isolate wraps text with direction marks`() {
        assertTrue("abc".ltrIsolated().startsWith("\u2066"))
        assertTrue("abc".ltrIsolated().endsWith("\u2069"))
    }
}
