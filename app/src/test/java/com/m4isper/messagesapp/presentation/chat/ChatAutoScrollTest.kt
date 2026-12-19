package com.m4isper.messagesapp.presentation.chat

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
}
