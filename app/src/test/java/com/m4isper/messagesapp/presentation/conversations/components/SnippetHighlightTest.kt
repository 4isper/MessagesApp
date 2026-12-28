package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SnippetHighlightTest {
    @Test
    fun `snippet keeps context and highlights every occurrence`() {
        val body = "начало " + "x".repeat(60) + " Код 1234 и снова код 1234 конец"
        val snippet = highlightedSnippet(body, "код", Color.Red, contextChars = 10)

        assertTrue(snippet.text.contains("Код 1234"))
        assertTrue(snippet.text.startsWith("…"))
        assertEquals(2, snippet.spanStyles.size)
        assertTrue(snippet.spanStyles.all { it.item.color == Color.Red })
    }

    @Test
    fun `long body without match is truncated with ellipsis`() {
        val body = "а".repeat(200)
        val snippet = highlightedSnippet(body, "нет", Color.Red)

        assertEquals(141, snippet.text.length)
        assertTrue(snippet.text.endsWith("…"))
        assertTrue(snippet.spanStyles.isEmpty())
    }
}
