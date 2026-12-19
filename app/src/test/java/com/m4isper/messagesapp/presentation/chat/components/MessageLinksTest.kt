package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MessageLinksTest {
    @Test
    fun `url and phone number become marked links`() {
        val body = "See https://example.com and call +79990001122"

        val linked = linkifyMessage(body, Color.Blue)

        assertEquals(body, linked.text.text)
        assertEquals(listOf("https://example.com", "tel:+79990001122"), linked.links.map { it.url })
        val first = linked.links.first()
        assertEquals("https://example.com", linked.text.text.substring(first.start, first.end))
    }

    @Test
    fun `search query adds highlight style over plain text`() {
        val linked =
            linkifyMessage("Код 1234, снова 1234", Color.Blue, highlightQuery = "1234", highlightColor = Color.Yellow)

        assertEquals(2, linked.text.spanStyles.count { it.item.background == Color.Yellow })
        assertTrue(linked.links.isEmpty())
    }

    @Test
    fun `plain text has no links`() {
        val linked = linkifyMessage("Просто сообщение без ссылок", Color.Blue)

        assertTrue(linked.links.isEmpty())
        assertEquals("Просто сообщение без ссылок", linked.text.text)
    }
}
