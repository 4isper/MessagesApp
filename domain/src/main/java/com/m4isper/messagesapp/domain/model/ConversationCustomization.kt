package com.m4isper.messagesapp.domain.model

/**
 * Локальное оформление чата, которое провайдер не хранит: своё имя вместо
 * номера или списка участников группы, заметка и цвет аватара.
 */
data class ConversationCustomization(
    val title: String = "",
    val note: String = "",
    val colorIndex: Int? = null,
) {
    val isEmpty: Boolean
        get() = title.isBlank() && note.isBlank() && colorIndex == null

    companion object {
        const val COLOR_COUNT = 8
        private const val MAX_TITLE_LENGTH = 60
        private const val MAX_NOTE_LENGTH = 200

        fun normalizeTitle(title: String): String = title.trim().take(MAX_TITLE_LENGTH)

        fun normalizeNote(note: String): String = note.trim().take(MAX_NOTE_LENGTH)

        fun normalizeColor(index: Int?): Int? = index?.takeIf { it in 0 until COLOR_COUNT }
    }
}
