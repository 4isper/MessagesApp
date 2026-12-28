package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class ChatTimelineTest {
    private val zone = ZoneId.of("Europe/Moscow")

    private fun message(
        id: Long,
        timestampMillis: Long,
        isMms: Boolean = false,
    ) = Message(
        id = id,
        threadId = 1L,
        address = "+79990001122",
        body = "text-$id",
        timestampMillis = timestampMillis,
        direction = MessageDirection.INCOMING,
        status = MessageStatus.RECEIVED,
        isRead = true,
        isMms = isMms,
    )

    private fun millisOf(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Long =
        LocalDate
            .of(year, month, day)
            .atTime(hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun `empty conversation gives an empty timeline`() {
        assertTrue(buildChatTimeline(emptyList(), zone).isEmpty())
    }

    @Test
    fun `messages of one day share a single header`() {
        val timeline =
            buildChatTimeline(
                listOf(
                    message(1, millisOf(2026, 12, 19, 9, 0)),
                    message(2, millisOf(2026, 12, 19, 9, 5)),
                ),
                zone,
            )
        assertEquals(3, timeline.size)
        assertEquals(LocalDate.of(2026, 12, 19), (timeline[0] as ChatTimelineItem.DayHeader).date)
        assertEquals("message-sms-1", timeline[1].key)
        assertEquals("message-sms-2", timeline[2].key)
    }

    @Test
    fun `new day inserts another header`() {
        val timeline =
            buildChatTimeline(
                listOf(
                    message(1, millisOf(2026, 12, 18, 23, 50)),
                    message(2, millisOf(2026, 12, 19, 0, 10)),
                ),
                zone,
            )
        assertEquals(4, timeline.size)
        assertEquals(LocalDate.of(2026, 12, 18), (timeline[0] as ChatTimelineItem.DayHeader).date)
        assertEquals(LocalDate.of(2026, 12, 19), (timeline[2] as ChatTimelineItem.DayHeader).date)
    }

    @Test
    fun `sms and mms with the same id have different keys`() {
        val timeline =
            buildChatTimeline(
                listOf(
                    message(1, millisOf(2026, 12, 19, 9, 0)),
                    message(1, millisOf(2026, 12, 19, 9, 1), isMms = true),
                ),
                zone,
            )
        assertEquals("message-sms-1", timeline[1].key)
        assertEquals("message-mms-1", timeline[2].key)
    }
}
