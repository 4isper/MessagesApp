package com.m4isper.messagesapp.data.flags

import com.m4isper.messagesapp.domain.model.ConversationCustomization
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsConversationCustomizationStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `customization survives a new instance with quotes and newlines intact`() =
        runTest {
            val store = SharedPrefsConversationCustomizationStore(context)
            store.setCustomization(7L, ConversationCustomization("Семья \"Лето\"", "Строка 1\nСтрока 2", 4))
            store.setCustomization(8L, ConversationCustomization(title = "Банк", colorIndex = 0))

            val restored = SharedPrefsConversationCustomizationStore(context).observeCustomizations().first()
            assertEquals("Семья \"Лето\"", restored.getValue(7L).title)
            assertEquals("Строка 1\nСтрока 2", restored.getValue(7L).note)
            assertEquals(4, restored.getValue(7L).colorIndex)
            assertEquals("Банк", restored.getValue(8L).title)
            assertEquals(0, restored.getValue(8L).colorIndex)
            assertEquals("", restored.getValue(8L).note)
        }

    @Test
    fun `empty customization removes the entry and corrupt json falls back to empty`() =
        runTest {
            val store = SharedPrefsConversationCustomizationStore(context)
            store.setCustomization(7L, ConversationCustomization(title = "Семья"))
            store.setCustomization(7L, ConversationCustomization())
            assertTrue(store.observeCustomizations().first().isEmpty())

            context
                .getSharedPreferences(
                    "conversation_customization",
                    0,
                ).edit()
                .putString("items_json", "{oops")
                .commit()
            assertTrue(SharedPrefsConversationCustomizationStore(context).observeCustomizations().first().isEmpty())
        }

    @Test
    fun `prune removes customization of missing threads and persists the rest`() =
        runTest {
            val store = SharedPrefsConversationCustomizationStore(context)
            store.setCustomization(7L, ConversationCustomization(title = "Семья"))
            store.setCustomization(8L, ConversationCustomization(title = "Работа", colorIndex = 2))
            store.setCustomization(9L, ConversationCustomization(note = "В корзине"))

            store.prune(setOf(8L, 9L))

            val restored = SharedPrefsConversationCustomizationStore(context).observeCustomizations().first()
            assertEquals(setOf(8L, 9L), restored.keys)
            assertEquals("Работа", restored.getValue(8L).title)
            assertEquals("В корзине", restored.getValue(9L).note)
        }
}
