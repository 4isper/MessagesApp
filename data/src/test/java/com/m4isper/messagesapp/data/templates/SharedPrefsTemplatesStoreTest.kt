package com.m4isper.messagesapp.data.templates

import com.m4isper.messagesapp.domain.model.MessageTemplate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsTemplatesStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `template with category survives a new store instance and is removed by id`() =
        runBlocking {
            val store = SharedPrefsTemplatesStore(context)
            store.addTemplate(MessageTemplate("t1", "  Привет, {name}  ", "  Друзья  "))
            store.addTemplate(MessageTemplate("t2", "Привет, {name}", "Друзья"))
            store.addTemplate(MessageTemplate("t3", "Оплата получена", ""))

            val restored = SharedPrefsTemplatesStore(context).observeTemplates().first()
            assertEquals(listOf("t1", "t3"), restored.map { it.id })
            assertEquals("Привет, {name}", restored.first().text)
            assertEquals("Друзья", restored.first().category)

            store.removeTemplate("t1")
            val afterRemove = SharedPrefsTemplatesStore(context).observeTemplates().first()
            assertEquals(listOf("t3"), afterRemove.map { it.id })
        }

    @Test
    fun `legacy string templates are migrated with generated ids`() =
        runBlocking {
            context
                .getSharedPreferences("message_templates", 0)
                .edit()
                .putString("templates", "[\"Старый ответ\", \"Ещё один\"]")
                .commit()

            val restored = SharedPrefsTemplatesStore(context).observeTemplates().first()

            assertEquals(listOf("Старый ответ", "Ещё один"), restored.map { it.text })
            assertTrue(restored.all { it.id.startsWith("legacy-") && it.category.isEmpty() })
            SharedPrefsTemplatesStore(context).removeTemplate("legacy-0")
            assertEquals(
                listOf("Ещё один"),
                SharedPrefsTemplatesStore(context).observeTemplates().first().map { it.text },
            )
        }
}
