package com.m4isper.messagesapp.presentation.conversations.components

import org.junit.Assert.assertEquals
import org.junit.Test

class NewMessageDialogTest {
    @Test
    fun `empty field takes picked numbers separated by comma`() {
        assertEquals("+79990001122, +79990003344", mergeRecipients("", listOf("+79990001122", "+79990003344")))
    }

    @Test
    fun `picked numbers are appended to already typed recipients without duplicates`() {
        assertEquals(
            "+79990001122, +79990003344",
            mergeRecipients("+79990001122", listOf("+79990001122", "+79990003344")),
        )
    }

    @Test
    fun `blank picked numbers are ignored and existing text is kept`() {
        assertEquals("123", mergeRecipients(" 123 ", listOf("  ")))
    }
}
