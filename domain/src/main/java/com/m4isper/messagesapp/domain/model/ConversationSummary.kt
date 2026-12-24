package com.m4isper.messagesapp.domain.model

/** Строка списка диалогов: последнее сообщение, участники и счётчики. */
data class ConversationSummary(
    val threadId: Long,
    val participants: List<Participant>,
    val snippet: String,
    val dateMillis: Long,
    val unreadCount: Int,
    val messageCount: Int,
    /** Сохранённый черновик строки: список показывает его вместо последнего сообщения. */
    val draft: String? = null,
    /** Диалог закреплён наверху списка. */
    val pinned: Boolean = false,
    /** Уведомления этого диалога приходят без звука. */
    val muted: Boolean = false,
    /** Локальное имя чата вместо номера или участников группы; пусто — не задано. */
    val customTitle: String = "",
    /** Локальная заметка, видимая только владельцу устройства. */
    val customNote: String = "",
    /** Индекс цвета аватара из [com.m4isper.messagesapp.domain.model.ConversationCustomization.COLOR_COUNT]. */
    val customColor: Int? = null,
) {
    val primary: Participant?
        get() = participants.firstOrNull()

    val isGroup: Boolean
        get() = participants.size > 1

    /** Заголовок строки: локальное имя, иначе имя контакта/номер или участники группы. */
    val title: String
        get() = customTitle.ifBlank { participants.joinToString(separator = ", ") { it.label } }

    val hasUnread: Boolean
        get() = unreadCount > 0
}
