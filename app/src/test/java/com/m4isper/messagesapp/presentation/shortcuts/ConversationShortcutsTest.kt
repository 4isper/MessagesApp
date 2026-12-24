package com.m4isper.messagesapp.presentation.shortcuts

import androidx.core.content.pm.ShortcutManagerCompat
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ConversationShortcutsTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `dynamic shortcuts are long lived direct share targets`() =
        runTest {
            val conversation =
                ConversationSummary(
                    threadId = 5L,
                    participants = listOf(Participant(address = "+79990001122", displayName = "Анна")),
                    snippet = "Привет",
                    dateMillis = 1_000L,
                    unreadCount = 1,
                    messageCount = 1,
                )

            ConversationShortcuts.update(context, listOf(conversation), enabled = true)

            val shortcut = ShortcutManagerCompat.getDynamicShortcuts(context).single()
            assertEquals("chat_5", shortcut.id)
            assertTrue(shortcut.categories.orEmpty().contains(ConversationShortcuts.SHARE_CATEGORY))
            assertEquals("Анна", shortcut.shortLabel.toString())
            assertEquals(5L, shortcut.intent.getLongExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, -1L))
            assertEquals("+79990001122", shortcut.intent.getStringExtra(IncomingSmsNotifier.EXTRA_ADDRESS))
        }

    @Test
    fun `publish chat shortcut pushes a long lived shortcut for the thread`() {
        val id = ConversationShortcuts.publishChatShortcut(context, 77L, "+79990003344", "Иван", 12L)

        assertEquals("chat_77", id)
        val shortcut = ShortcutManagerCompat.getDynamicShortcuts(context).single { it.id == "chat_77" }
        assertTrue(shortcut.categories.orEmpty().contains(ConversationShortcuts.SHARE_CATEGORY))
        assertEquals(77L, shortcut.intent.getLongExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, -1L))
        assertEquals(12L, shortcut.intent.getLongExtra(IncomingSmsNotifier.EXTRA_CONTACT_ID, -1L))
    }

    @Test
    fun `shortcut ids round trip and reject foreign values`() {
        assertEquals("chat_9", ConversationShortcuts.shortcutId(9L))
        assertEquals(9L, ConversationShortcuts.threadIdOf("chat_9"))
        assertNull(ConversationShortcuts.threadIdOf("chat_"))
        assertNull(ConversationShortcuts.threadIdOf("chat_0"))
        assertNull(ConversationShortcuts.threadIdOf("other_9"))
        assertNull(ConversationShortcuts.threadIdOf(null))
    }
}
