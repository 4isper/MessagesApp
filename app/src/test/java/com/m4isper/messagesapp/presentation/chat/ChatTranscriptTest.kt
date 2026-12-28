package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MmsAttachment
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class ChatTranscriptTest {
    private fun message(
        id: Long,
        at: String,
        body: String,
        outgoing: Boolean = false,
        address: String = "+79990001122",
        sender: String = "",
        attachments: List<MmsAttachment> = emptyList(),
    ) = Message(
        id = id,
        threadId = 7L,
        address = address,
        body = body,
        timestampMillis = Instant.parse(at).toEpochMilli(),
        direction = if (outgoing) MessageDirection.OUTGOING else MessageDirection.INCOMING,
        status = if (outgoing) MessageStatus.SENT else MessageStatus.RECEIVED,
        isRead = true,
        isMms = attachments.isNotEmpty(),
        senderLabel = sender,
        attachments = attachments,
    )

    @Test
    fun `transcript groups days labels sender and includes attachments`() {
        val entries =
            buildChatTranscript(
                messages =
                    listOf(
                        message(1, "2026-12-24T10:15:00Z", "Привет", sender = "Анна"),
                        message(2, "2026-12-24T10:16:30Z", "Как дела?", outgoing = true),
                        message(
                            3,
                            "2026-12-25T09:00:00Z",
                            "",
                            address = "+79990003344",
                            attachments = listOf(MmsAttachment(11, "image/jpeg", "photo.jpg")),
                        ),
                    ),
                title = "Анна",
                printedAtLabel = "Printed: 24 December 2026",
                zone = ZoneOffset.UTC,
                locale = Locale.ENGLISH,
                timePattern = "HH:mm",
                outgoingLabel = "You",
                attachmentLabel = { attachment -> "Attachment: ${attachment.fileName}" },
            )

        assertEquals(
            listOf(
                TranscriptEntry(TranscriptKind.TITLE, "Анна"),
                TranscriptEntry(TranscriptKind.SUBTITLE, "Printed: 24 December 2026"),
                TranscriptEntry(TranscriptKind.DATE, "24 December 2026"),
                TranscriptEntry(TranscriptKind.MESSAGE, "[10:15] Анна: Привет"),
                TranscriptEntry(TranscriptKind.MESSAGE, "[10:16] You: Как дела?"),
                TranscriptEntry(TranscriptKind.DATE, "25 December 2026"),
                TranscriptEntry(
                    TranscriptKind.MESSAGE,
                    "[09:00] +79990003344\nAttachment: photo.jpg",
                ),
            ),
            entries,
        )
    }

    @Test
    fun `transcript text joins entries and separates days with a blank line`() {
        val text =
            transcriptToText(
                listOf(
                    TranscriptEntry(TranscriptKind.TITLE, "Анна"),
                    TranscriptEntry(TranscriptKind.SUBTITLE, "Printed: 24 December 2026"),
                    TranscriptEntry(TranscriptKind.DATE, "24 December 2026"),
                    TranscriptEntry(TranscriptKind.MESSAGE, "[10:15] Анна: Привет"),
                    TranscriptEntry(TranscriptKind.DATE, "25 December 2026"),
                    TranscriptEntry(TranscriptKind.MESSAGE, "[09:00] Анна\nAttachment: photo.jpg"),
                ),
            )

        assertEquals(
            "Анна\nPrinted: 24 December 2026\n\n24 December 2026\n[10:15] Анна: Привет\n\n" +
                "25 December 2026\n[09:00] Анна\nAttachment: photo.jpg",
            text,
        )
    }
}
