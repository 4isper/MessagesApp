package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.backup.TextExportChat
import com.m4isper.messagesapp.domain.backup.TextExportOptions
import com.m4isper.messagesapp.domain.backup.buildHtmlExport
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class HtmlExportTest {
    private fun at(iso: String): Long = Instant.parse(iso).toEpochMilli()

    private fun options() =
        TextExportOptions(
            header = "Conversation export",
            exportedAtLabel = "Exported",
            outgoingLabel = "You",
            attachmentLabel = "Attachment:",
            fallbackTitle = "Unknown number",
            noMessagesLabel = "No messages",
            locale = Locale.ENGLISH,
            zone = ZoneOffset.UTC,
            timePattern = "HH:mm",
        )

    @Test
    fun `html export embeds styles and image data urls and escapes user text`() {
        val chats =
            listOf(
                TextExportChat(
                    title = "Анна <script>",
                    isGroup = false,
                    messages =
                        listOf(
                            BackupMessage(
                                address = "+79990001122",
                                body = "Привет & <b>мир</b>\nвторая строка",
                                timestampMillis = at("2026-12-24T10:15:00Z"),
                                outgoing = false,
                                read = true,
                                isMms = true,
                                attachments =
                                    listOf(
                                        BackupAttachment("image/jpeg", "photo.jpg", "AQID"),
                                        BackupAttachment("application/pdf", "doc.pdf"),
                                    ),
                            ),
                            BackupMessage(
                                address = "+79990001122",
                                body = "Ответ",
                                timestampMillis = at("2026-12-24T10:16:00Z"),
                                outgoing = true,
                                read = true,
                            ),
                        ),
                ),
            )

        val html = buildHtmlExport(chats, exportedAtMillis = at("2026-12-24T14:30:00Z"), options = options())

        assertTrue(html.startsWith("<!DOCTYPE html><html lang=\"en\">"))
        assertTrue(html.contains("<title>Conversation export</title>"))
        assertTrue(html.contains("<h2>Анна &lt;script&gt;</h2>"))
        assertTrue(html.contains("Привет &amp; &lt;b&gt;мир&lt;/b&gt;"))
        assertTrue(html.contains("24 December 2026"))
        assertTrue(html.contains("10:15"))
        assertTrue(html.contains("class=\"msg incoming\""))
        assertTrue(html.contains("class=\"msg outgoing\""))
        assertTrue(html.contains("src=\"data:image/jpeg;base64,AQID\""))
        assertTrue(html.contains("Attachment: doc.pdf"))
        assertTrue(html.contains("background: #eef2f3"))
        assertFalse(html.contains("<script>"))
    }

    @Test
    fun `empty chat shows the localized placeholder and fallback title`() {
        val html =
            buildHtmlExport(
                listOf(TextExportChat(title = "", isGroup = false, messages = emptyList())),
                exportedAtMillis = at("2026-12-24T14:30:00Z"),
                options = options(),
            )

        assertTrue(html.contains("<h2>Unknown number</h2>"))
        assertTrue(html.contains("No messages"))
        assertEquals(1, Regex("<section class=\"chat\">").findAll(html).count())
    }
}
