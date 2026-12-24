package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.repository.TemplatesStore
import com.m4isper.messagesapp.domain.usecase.AddTemplateUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveTemplatesUseCase
import com.m4isper.messagesapp.domain.usecase.RemoveTemplateUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TemplatesTest {
    private class FakeTemplatesStore : TemplatesStore {
        val state = MutableStateFlow<List<MessageTemplate>>(emptyList())

        override fun observeTemplates(): Flow<List<MessageTemplate>> = state

        override suspend fun addTemplate(template: MessageTemplate) {
            state.value = state.value + template
        }

        override suspend fun removeTemplate(id: String) {
            state.value = state.value.filterNot { it.id == id }
        }
    }

    @Test
    fun `adding template trims text and category and assigns unique ids`() =
        runTest {
            val store = FakeTemplatesStore()
            val add = AddTemplateUseCase(store)

            add("  Привет, {name}  ", "  Друзья ")
            add("   ")
            add("Оплата получена")

            val templates = ObserveTemplatesUseCase(store)().first()
            assertEquals(2, templates.size)
            assertEquals("Привет, {name}", templates.first().text)
            assertEquals("Друзья", templates.first().category)
            assertTrue(templates.first().id.isNotBlank())
            assertTrue(templates[1].category.isEmpty())

            RemoveTemplateUseCase(store)(templates.first().id)
            assertEquals(listOf("Оплата получена"), ObserveTemplatesUseCase(store)().first().map { it.text })
        }
}
