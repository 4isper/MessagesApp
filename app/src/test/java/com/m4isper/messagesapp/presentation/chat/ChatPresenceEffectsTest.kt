package com.m4isper.messagesapp.presentation.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatPresenceEffectsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `unread incoming in an already open chat marks it read again`() {
        var marks = 0
        val readIncoming = message(id = 1L, isRead = true)
        val unreadIncoming = message(id = 2L, isRead = false)
        val content = mutableStateOf<Loadable<List<Message>>>(Loadable.Content(listOf(readIncoming)))
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatPresenceEffects(
                    threadId = THREAD_ID,
                    address = ADDRESS,
                    content = content.value,
                    hasMessages = true,
                    onMarkRead = { marks += 1 },
                    onAutoFocus = {},
                )
            }
        }
        compose.waitForIdle()
        assertEquals(0, marks)

        content.value = Loadable.Content(listOf(readIncoming, unreadIncoming))
        compose.waitForIdle()

        assertEquals(1, marks)
    }

    @Test
    fun `opening a chat with unread incoming marks it read once`() {
        var marks = 0
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatPresenceEffects(
                    threadId = THREAD_ID,
                    address = ADDRESS,
                    content = Loadable.Content(listOf(message(id = 1L, isRead = false))),
                    hasMessages = true,
                    onMarkRead = { marks += 1 },
                    onAutoFocus = {},
                )
            }
        }
        compose.waitForIdle()

        assertEquals(1, marks)
    }

    private fun message(
        id: Long,
        isRead: Boolean,
    ): Message =
        Message(
            id = id,
            threadId = THREAD_ID,
            address = ADDRESS,
            body = "Текст $id",
            timestampMillis = id,
            direction = MessageDirection.INCOMING,
            status = MessageStatus.RECEIVED,
            isRead = isRead,
        )

    private companion object {
        const val THREAD_ID = 7L
        const val ADDRESS = "+79990001122"
    }
}
