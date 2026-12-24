package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.MessageTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateSuggestionsTest {
    private val address = MessageTemplate("t1", "Мой адрес: улица Ленина, 1", "Встречи")
    private val time = MessageTemplate("t2", "Буду в 18:00", "Время")
    private val hello = MessageTemplate("t3", "Привет! Чем могу помочь?", "Приветствие")
    private val thanks = MessageTemplate("t4", "Пожалуйста, обращайтесь!", "")
    private val templates = listOf(address, time, hello, thanks)

    @Test
    fun `address and time questions suggest the matching templates first`() {
        assertEquals(listOf(address), suggestTemplates(templates, "Скинь адрес, пожалуйста"))
        val timeSuggestions = suggestTemplates(templates, "Во сколько ты будешь?")
        assertEquals(time, timeSuggestions.first())
        assertTrue(timeSuggestions.size <= 3)
    }

    @Test
    fun `greetings and thanks match by word or phrase hints`() {
        assertEquals(listOf(hello), suggestTemplates(templates, "Привет"))
        assertEquals(listOf(thanks), suggestTemplates(templates, "Спасибо большое"))
    }

    @Test
    fun `unrelated text, blank incoming and missing templates give no suggestions`() {
        assertTrue(suggestTemplates(templates, "Случайный текст без совпадений").isEmpty())
        assertTrue(suggestTemplates(templates, "   ").isEmpty())
        assertTrue(suggestTemplates(templates, null).isEmpty())
        assertTrue(suggestTemplates(emptyList(), "Привет").isEmpty())
    }

    @Test
    fun `result is limited to three templates`() {
        val many = (1..5).map { index -> MessageTemplate("t$index", "Привет вариант $index", "") }
        assertEquals(3, suggestTemplates(many, "Привет", limit = 3).size)
    }
}
