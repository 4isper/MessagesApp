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
) {
    val primary: Participant?
        get() = participants.firstOrNull()

    val isGroup: Boolean
        get() = participants.size > 1

    /** Заголовок строки: имя контакта или номер; для группы — перечисление участников. */
    val title: String
        get() = participants.joinToString(separator = ", ") { it.label }

    val hasUnread: Boolean
        get() = unreadCount > 0
}
