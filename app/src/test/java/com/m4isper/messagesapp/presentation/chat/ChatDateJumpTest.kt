package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZoneOffset

class ChatDateJumpTest {
    private fun message(
        id: Long,
        timestamp: Long,
    ) = Message(
        id = id,
        threadId = 5L,
        address = "+79990001122",
        body = "Текст $id",
        timestampMillis = timestamp,
        direction = MessageDirection.INCOMING,
        status = MessageStatus.RECEIVED,
        isRead = true,
    )

    private val messages =
        listOf(
            message(1L, 1_000L),
            message(2L, 2_000L),
            message(3L, 5_000L),
            message(4L, 9_000L),
        )

    @Test
    fun `jump picks the first message on or after the selected day start`() {
        assertEquals("sms-2", jumpToDateKey(messages, 1_500L))
        assertEquals("sms-3", jumpToDateKey(messages, 3_000L))
    }

    @Test
    fun `jump before history goes to first message and after history goes to last`() {
        assertEquals("sms-1", jumpToDateKey(messages, 0L))
        assertEquals("sms-4", jumpToDateKey(messages, 20_000L))
        assertNull(jumpToDateKey(emptyList(), 1_000L))
    }

    @Test
    fun `date picker utc date converts to local day start`() {
        val utcDay = 1_700_006_400_000L // 2023-11-15T00:00:00Z
        val utc = utcDateMillisToLocalDayStart(utcDay, ZoneOffset.UTC)
        assertEquals(utcDay, utc)
        val plusThree = utcDateMillisToLocalDayStart(utcDay, ZoneId.of("Europe/Moscow"))
        assertEquals(utcDay - 3 * 3_600_000L, plusThree)
    }
}
