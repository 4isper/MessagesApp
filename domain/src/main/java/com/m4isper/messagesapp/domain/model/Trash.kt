package com.m4isper.messagesapp.domain.model

/** Удалённый чат в корзине: метаданные для списка и сохранённые сообщения внутри файла. */
data class TrashEntry(
    val id: String,
    val title: String,
    val deletedAtMillis: Long,
    val messageCount: Int,
    val preview: String = "",
    /** Исходный threadId: по нему при восстановлении переносятся локальные настройки чата. */
    val sourceThreadId: Long? = null,
)

/** Правила корзины: удалённые чаты хранятся ровно 30 дней. */
object Trash {
    const val RETENTION_DAYS = 30
    const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
    const val RETENTION_MILLIS = RETENTION_DAYS * MILLIS_PER_DAY

    fun isExpired(
        deletedAtMillis: Long,
        nowMillis: Long,
    ): Boolean = nowMillis - deletedAtMillis >= RETENTION_MILLIS
}
