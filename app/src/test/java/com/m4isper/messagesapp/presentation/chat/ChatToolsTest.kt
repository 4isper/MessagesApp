package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.conversations.components.parseRecipients
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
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

    @Test
    fun `template variable is replaced with the contact name`() {
        assertEquals("Анна, добрый день!", applyTemplateVariables("{name}, добрый день!", " Анна "))
        assertEquals(", без имени", applyTemplateVariables("{name}, без имени", ""))
        assertEquals("Без переменных", applyTemplateVariables("Без переменных", "Анна"))
    }

    @Test
    fun `unread anchor is shown only for regular chat open without focus target`() {
        assertEquals("sms-2", unreadAnchorKey(firstUnreadKey = "sms-2", focusMessageKey = null))
        assertEquals(null, unreadAnchorKey(firstUnreadKey = "sms-2", focusMessageKey = "sms-9"))
        assertEquals(null, unreadAnchorKey(firstUnreadKey = null, focusMessageKey = null))
        assertEquals(null, unreadAnchorKey(firstUnreadKey = null, focusMessageKey = "sms-9"))
    }

    @Test
    fun `unread incoming is detected only for received incoming messages`() {
        assertFalse(hasUnreadIncoming(Loadable.Empty))
        assertFalse(hasUnreadIncoming(Loadable.Content(listOf(message(id = 1L, isRead = true)))))
        assertFalse(
            hasUnreadIncoming(
                Loadable.Content(
                    listOf(message(id = 1L, isRead = false, direction = MessageDirection.OUTGOING)),
                ),
            ),
        )
        assertTrue(hasUnreadIncoming(Loadable.Content(listOf(message(id = 1L, isRead = false)))))
    }

    @Test
    fun `template search matches text and category and filters by category`() {
        val templates =
            listOf(
                MessageTemplate("1", "Привет, {name}", "Друзья"),
                MessageTemplate("2", "Оплата получена", "Работа"),
                MessageTemplate("3", "Доброе утро", ""),
            )
        assertEquals(listOf("1"), filterTemplates(templates, "привет").map { it.id })
        assertEquals(listOf("2"), filterTemplates(templates, "работа").map { it.id })
        assertEquals(listOf("3"), filterTemplates(templates, "доб").map { it.id })
        assertEquals(listOf("2"), filterTemplates(templates, "", "Работа").map { it.id })
        assertEquals(3, filterTemplates(templates, "  ").size)
    }

    private fun message(
        id: Long,
        isRead: Boolean,
        direction: MessageDirection = MessageDirection.INCOMING,
    ): Message =
        Message(
            id = id,
            threadId = 7L,
            address = "+79990001122",
            body = "Текст",
            timestampMillis = id,
            direction = direction,
            status = MessageStatus.RECEIVED,
            isRead = isRead,
        )
}
