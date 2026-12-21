package com.m4isper.messagesapp.domain.model

/**
 * Действие, которое выполняет свайп по карточке диалога.
 * [NONE] выключает направление: жест не срабатывает и подсветка не появляется.
 */
enum class SwipeAction {
    ARCHIVE,
    DELETE,
    BLOCK,
    MARK_READ,
    MARK_UNREAD,
    CALL,
    PIN,
    MUTE,
    NONE,
    ;

    companion object {
        /** Свайп от начала строки по умолчанию убирает диалог в архив. */
        val DEFAULT_START = ARCHIVE

        /** Свайп от конца строки по умолчанию удаляет диалог. */
        val DEFAULT_END = DELETE
    }
}
