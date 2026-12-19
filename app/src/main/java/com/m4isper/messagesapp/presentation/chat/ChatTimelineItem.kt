package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Элемент ленты переписки: заголовок дня или пузырь сообщения. */
sealed interface ChatTimelineItem {
    val key: String

    data class DayHeader(
        val date: LocalDate,
        override val key: String = "day-$date",
    ) : ChatTimelineItem

    data class Bubble(
        val message: Message,
        override val key: String = "message-${message.stableKey}",
    ) : ChatTimelineItem
}

/** Разбивает сообщения на ленту с заголовками дней в часовом поясе устройства. */
fun buildChatTimeline(
    messages: List<Message>,
    zone: ZoneId,
): List<ChatTimelineItem> {
    val items = mutableListOf<ChatTimelineItem>()
    var currentDay: LocalDate? = null
    messages.forEach { message ->
        val day = Instant.ofEpochMilli(message.timestampMillis).atZone(zone).toLocalDate()
        if (day != currentDay) {
            items += ChatTimelineItem.DayHeader(day)
            currentDay = day
        }
        items += ChatTimelineItem.Bubble(message)
    }
    return items
}
