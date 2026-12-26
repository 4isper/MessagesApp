package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChatAutoScrollTest {
    @Test
    fun `stays pinned to bottom when the last item was visible`() {
        assertTrue(
            shouldAutoScrollToLatest(
                previousItemCount = 10,
                lastVisibleIndex = 9,
                ownMessageAppended = false,
            ),
        )
    }

    @Test
    fun `does not steal scroll position while reading history`() {
        assertFalse(
            shouldAutoScrollToLatest(
                previousItemCount = 10,
                lastVisibleIndex = 4,
                ownMessageAppended = false,
            ),
        )
    }

    @Test
    fun `own sent message always scrolls to latest`() {
        assertTrue(
            shouldAutoScrollToLatest(
                previousItemCount = 10,
                lastVisibleIndex = 2,
                ownMessageAppended = true,
            ),
        )
    }

    @Test
    fun `empty previous list does not decide by visibility`() {
        assertFalse(
            shouldAutoScrollToLatest(
                previousItemCount = 0,
                lastVisibleIndex = 0,
                ownMessageAppended = false,
            ),
        )
    }

    @Test
    fun `opens at first unread only when its divider is hidden or clipped`() {
        assertTrue(shouldScrollToUnread(unreadItemIndex = 4, visibleOffset = null))
        assertTrue(shouldScrollToUnread(unreadItemIndex = 4, visibleOffset = -12))
        assertFalse(shouldScrollToUnread(unreadItemIndex = 4, visibleOffset = 0))
        assertFalse(shouldScrollToUnread(unreadItemIndex = 4, visibleOffset = 120))
        assertFalse(shouldScrollToUnread(unreadItemIndex = -1, visibleOffset = null))
    }

    @Test
    fun `scroll to latest button shows when user is above bottom or new messages arrived`() {
        assertFalse(shouldShowScrollToLatest(canScrollDown = false, hasNewBelow = false))
        assertTrue(shouldShowScrollToLatest(canScrollDown = true, hasNewBelow = false))
        assertTrue(shouldShowScrollToLatest(canScrollDown = false, hasNewBelow = true))
        assertTrue(shouldShowScrollToLatest(canScrollDown = true, hasNewBelow = true))
    }

    @Test
    fun `older page loads only when first unread is outside visible window`() {
        val visible = listOf(bubble("sms-3"))
        val all = listOf(message("sms-1"), message("sms-2"), message("sms-3"))

        assertTrue(needsOlderMessagesForUnread(visible, all, unreadKey = "sms-1", hasOlder = true))
        assertFalse(needsOlderMessagesForUnread(visible, all, unreadKey = "sms-3", hasOlder = true))
        assertFalse(needsOlderMessagesForUnread(visible, all, unreadKey = "sms-1", hasOlder = false))
        assertFalse(needsOlderMessagesForUnread(visible, all, unreadKey = null, hasOlder = true))
        assertFalse(needsOlderMessagesForUnread(visible, all, unreadKey = "sms-9", hasOlder = true))
    }

    private fun bubble(key: String): ChatTimelineItem.Bubble = ChatTimelineItem.Bubble(message(key))

    private fun message(key: String): Message =
        Message(
            id = key.substringAfter('-').toLong(),
            threadId = 1L,
            address = "+79990001122",
            body = key,
            timestampMillis = 1L,
            direction = MessageDirection.INCOMING,
            status = MessageStatus.RECEIVED,
            isRead = true,
        )
}
