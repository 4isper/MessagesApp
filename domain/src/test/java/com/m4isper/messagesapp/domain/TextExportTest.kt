package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.backup.TextExportChat
import com.m4isper.messagesapp.domain.backup.TextExportOptions
import com.m4isper.messagesapp.domain.backup.buildTextExport
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.usecase.BuildTextExportUseCase
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class TextExportTest {
    private fun at(iso: String): Long = Instant.parse(iso).toEpochMilli()

    private fun message(
        threadId: Long,
        body: String,
        timestampMillis: Long,
        outgoing: Boolean = false,
        address: String = "+79990001122",
        attachments: List<BackupAttachment> = emptyList(),
    ) = BackupMessage(
        address = address,
        body = body,
        timestampMillis = timestampMillis,
        outgoing = outgoing,
        read = true,
        isMms = attachments.isNotEmpty(),
        attachments = attachments,
        threadId = threadId,
    )

    private fun options(
        locale: Locale = Locale.ENGLISH,
        header: String = "Conversation export",
    ) = TextExportOptions(
        header = header,
        exportedAtLabel = "Exported",
        outgoingLabel = "You",
        attachmentLabel = "Attachment:",
        fallbackTitle = "Unknown number",
        noMessagesLabel = "No messages",
        locale = locale,
        zone = ZoneOffset.UTC,
        timePattern = "HH:mm",
    )

    @Test
    fun `text export lists chats with day headers senders attachments and empty fallback`() {
        val chats =
            listOf(
                TextExportChat(
                    title = "Анна",
                    isGroup = false,
                    messages =
                        listOf(
                            message(1L, "Привет", at("2026-12-24T10:15:00Z")),
                            message(1L, "Как дела?", at("2026-12-24T10:16:00Z"), outgoing = true),
                            message(
                                threadId = 1L,
                                body = "",
                                timestampMillis = at("2026-12-25T09:00:00Z"),
                                attachments = listOf(BackupAttachment("image/jpeg", "photo.jpg")),
                            ),
                        ),
                ),
                TextExportChat(
                    title = "Друзья",
                    isGroup = true,
                    messages =
                        listOf(
                            message(
                                threadId = 2L,
                                body = "Всем привет",
                                timestampMillis = at("2026-12-24T11:00:00Z"),
                                address = "+79990003344",
                            ),
                        ),
                ),
                TextExportChat(title = "", isGroup = false, messages = emptyList()),
            )

        val text = buildTextExport(chats, exportedAtMillis = at("2026-12-24T14:30:00Z"), options = options())

        assertEquals(
            listOf(
                "Conversation export",
                "Exported: 24 December 2026, 14:30",
                "",
                "=== Анна ===",
                "",
                "24 December 2026",
                "[10:15] Анна: Привет",
                "[10:16] You: Как дела?",
                "",
                "25 December 2026",
                "[09:00] Анна",
                "  [Attachment: photo.jpg]",
                "",
                "=== Друзья ===",
                "",
                "24 December 2026",
                "[11:00] +79990003344: Всем привет",
                "",
                "=== Unknown number ===",
                "No messages",
                "",
            ).joinToString(separator = "\n"),
            text,
        )
    }

    @Test
    fun `text export localizes dates and night times for russian`() {
        val chats =
            listOf(
                TextExportChat(
                    title = "Анна",
                    isGroup = false,
                    messages = listOf(message(1L, "Доброй ночи", at("2026-12-24T21:05:00Z"))),
                ),
            )
        val text =
            buildTextExport(
                chats = chats,
                exportedAtMillis = at("2026-12-24T22:10:00Z"),
                options = options(locale = Locale.forLanguageTag("ru"), header = "Экспорт переписки"),
            )

        assertTrue(text.startsWith("Экспорт переписки\nExported: 24 декабря 2026, 22:10\n"))
        assertTrue(text.contains("\n24 декабря 2026\n[21:05] Анна: Доброй ночи\n"))
    }

    @Test
    fun `use case groups loaded messages by thread and keeps chat order`() =
        runTest {
            val repository = FakeConversationRepository()
            repository.messages =
                listOf(
                    message(2L, "Второй чат", at("2026-12-24T11:00:00Z")),
                    message(1L, "Второй по времени", at("2026-12-24T10:20:00Z")),
                    message(1L, "Первый по времени", at("2026-12-24T10:10:00Z")),
                )
            val conversations =
                listOf(
                    summary(1L, "Анна", listOf(Participant("+79990001122", displayName = "Анна"))),
                    summary(2L, "Борис", listOf(Participant("+79990002233", displayName = "Борис"))),
                    summary(3L, "Пустой", listOf(Participant("+79990003344", displayName = "Пустой"))),
                )

            val text =
                BuildTextExportUseCase(repository)(
                    conversations = conversations,
                    exportedAtMillis = at("2026-12-24T14:30:00Z"),
                    options = options(),
                )

            assertEquals(setOf(1L, 2L, 3L), repository.requestedThreads)
            val anna = text.substringAfter("=== Анна ===").substringBefore("=== Борис ===")
            assertTrue(anna.indexOf("Первый по времени") < anna.indexOf("Второй по времени"))
            assertTrue(text.contains("=== Борис ===\n\n24 December 2026\n[11:00] Борис: Второй чат"))
            assertTrue(text.contains("=== Пустой ===\nNo messages"))
        }

    private fun summary(
        threadId: Long,
        title: String,
        participants: List<Participant>,
    ) = ConversationSummary(
        threadId = threadId,
        participants = participants,
        snippet = "",
        dateMillis = 1L,
        unreadCount = 0,
        messageCount = 1,
    )

    private class FakeConversationRepository : ConversationRepository {
        var messages: List<BackupMessage> = emptyList()
        var requestedThreads: Set<Long>? = null

        override fun observeConversations() = emptyFlow<List<ConversationSummary>>()

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun markUnread(threadId: Long) = Unit

        override suspend fun searchMessages(
            query: String,
            limit: Int,
        ) = emptyList<SearchMessageHit>()

        override suspend fun loadMessagesByKeys(keys: Set<String>) = emptyList<SearchMessageHit>()

        override suspend fun loadMessagesForBackup(): List<BackupMessage> = messages

        override suspend fun loadMessagesForBackup(threadIds: Set<Long>?): List<BackupMessage> {
            requestedThreads = threadIds
            return messages
        }

        override suspend fun importMessages(messages: List<BackupMessage>) = ImportWriteResult(0, 0, 0)

        override suspend fun deleteConversation(threadId: Long): Boolean = true
    }
}
