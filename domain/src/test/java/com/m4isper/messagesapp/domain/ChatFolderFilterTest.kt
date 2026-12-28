package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.filterByFolder
import com.m4isper.messagesapp.domain.conversations.folderUnreadCounts
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChatFolderFilterTest {
    private fun conversation(
        threadId: Long,
        unread: Int = 0,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000$threadId")),
        snippet = "Привет",
        dateMillis = threadId * 1_000L,
        unreadCount = unread,
        messageCount = 1,
    )

    private val folders =
        ChatFolders(
            folders = listOf(ChatFolder("family", "Семья"), ChatFolder("work", "Работа"), ChatFolder("empty", "Пусто")),
            assignments = mapOf(1L to "family", 2L to "family", 3L to "work", 4L to "missing"),
        )
    private val conversations =
        listOf(
            conversation(1, unread = 2),
            conversation(2),
            conversation(3, unread = 1),
            conversation(4),
            conversation(5),
        )

    @Test
    fun `folder filter keeps only assigned conversations and no folder keeps everything`() {
        assertEquals(listOf(1L, 2L), filterByFolder(conversations, folders, "family").map { it.threadId })
        assertEquals(listOf(3L), filterByFolder(conversations, folders, "work").map { it.threadId })
        assertEquals(emptyList<Long>(), filterByFolder(conversations, folders, "empty").map { it.threadId })
        assertEquals(conversations, filterByFolder(conversations, folders, null))
    }

    @Test
    fun `folder unread counts include only unread chats of each folder and hide zeros`() {
        assertEquals(mapOf("family" to 1, "work" to 1), folderUnreadCounts(conversations, folders))
        assertEquals(
            mapOf("family" to 2),
            folderUnreadCounts(
                conversations.map {
                    it.copy(
                        unreadCount =
                            if (it.threadId ==
                                2L
                            ) {
                                1
                            } else {
                                it.unreadCount
                            },
                    )
                },
                folders,
            ).filterKeys { it == "family" },
        )
        assertEquals(emptyMap<String, Int>(), folderUnreadCounts(emptyList(), folders))
    }

    @Test
    fun `folder model resolves folder of thread and threads in folder`() {
        assertEquals("Семья", folders.folderOf(1L)?.name)
        assertEquals(null, folders.folderOf(4L))
        assertEquals(setOf(1L, 2L), folders.threadIdsIn("family"))
    }
}
