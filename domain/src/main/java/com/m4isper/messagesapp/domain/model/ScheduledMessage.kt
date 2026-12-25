package com.m4isper.messagesapp.domain.model

import java.time.DayOfWeek

/** Вложение отложенной MMS: метаданные и путь к приватному файлу с байтами. */
data class ScheduledAttachment(
    val contentType: String,
    val fileName: String,
    /** Абсолютный путь в приватном хранилище приложения; чистится при отмене/отправке. */
    val filePath: String,
    /** Размер файла в байтах: нужен для проверки лимитов при добавлении вложений. */
    val sizeBytes: Long = 0L,
)

/** Отложенное SMS или MMS: уйдёт получателю в [sendAtMillis], пока жив будильник. */
data class ScheduledMessage(
    val id: String,
    val address: String,
    val body: String,
    val sendAtMillis: Long,
    val subscriptionId: Int? = null,
    val threadId: Long? = null,
    /** Повтор после успешной отправки: дни рождения, напоминания и т. п. */
    val repeat: RepeatRule = RepeatRule.NONE,
    /** Дни недели для [RepeatRule.SELECTED_DAYS]; пусто — будни. */
    val repeatDays: Set<DayOfWeek> = emptySet(),
    /** Тема отложенной MMS; пусто — сообщение уходит как SMS. */
    val subject: String = "",
    val attachments: List<ScheduledAttachment> = emptyList(),
) {
    /** Вложения или тема переводят отложенное сообщение в MMS (текст может быть пустым). */
    val isMms: Boolean
        get() = subject.isNotBlank() || attachments.isNotEmpty()
}
