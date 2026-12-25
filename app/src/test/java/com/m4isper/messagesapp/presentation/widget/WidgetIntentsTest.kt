package com.m4isper.messagesapp.presentation.widget

import com.m4isper.messagesapp.presentation.intent.ACTION_NEW_MESSAGE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class WidgetIntentsTest {
    @Test
    fun `widget new message action opens MainActivity with the new message action`() {
        val intent = newMessageIntent("com.m4isper.messagesapp")

        assertEquals(
            "com.m4isper.messagesapp/.MainActivity",
            intent.component?.flattenToShortString(),
        )
        assertEquals(ACTION_NEW_MESSAGE, intent.action)
    }

    private fun widgetRow(unread: Int) =
        WidgetConversation(
            threadId = 1L,
            address = "+79990001122",
            contactId = null,
            title = "Анна",
            snippet = "Привет",
            timeText = "12:00",
            unreadCount = unread,
            initial = "А",
            hasUnread = unread > 0,
        )

    @Test
    fun `widget unread total sums row counts`() {
        assertEquals(5, widgetUnreadTotal(listOf(widgetRow(2), widgetRow(0), widgetRow(3))))
        assertEquals(0, widgetUnreadTotal(emptyList()))
    }

    @Test
    fun `widget strings include mark all read and unread total labels`() {
        val strings = widgetStrings(RuntimeEnvironment.getApplication())
        assertTrue(strings.markAllRead.isNotBlank())
        assertTrue(strings.unreadTotal.contains("%1\$d"))
    }
}
