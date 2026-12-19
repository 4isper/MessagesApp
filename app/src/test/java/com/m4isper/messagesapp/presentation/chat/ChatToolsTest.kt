package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.presentation.conversations.components.parseRecipients
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChatToolsTest {
    @Test
    fun `reply template fills empty draft or appends to typed text`() {
        assertEquals("Привет", applyReplyTemplate("", "Привет"))
        assertEquals("Набрано Привет", applyReplyTemplate("Набрано  ", "Привет"))
    }

    @Test
    fun `recipients split by commas semicolons and new lines and stay unique`() {
        assertEquals(
            listOf("+79990001122", "+79990003344", "+79990005566"),
            parseRecipients("+79990001122, +79990003344; +79990005566\n+79990001122"),
        )
        assertEquals(emptyList<String>(), parseRecipients("  , ; \n"))
    }
}
