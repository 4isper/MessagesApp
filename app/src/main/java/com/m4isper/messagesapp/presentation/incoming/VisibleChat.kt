package com.m4isper.messagesapp.presentation.incoming

/**
 * Какой диалог сейчас открыт на переднем плане. Приёмник входящих смотрит сюда,
 * чтобы не показывать уведомление по переписке, которая и так на экране.
 * Живёт в процессе приложения: приёмник и UI всегда в одном процессе.
 */
object VisibleChat {
    @Volatile
    var threadId: Long? = null
        private set

    fun enter(id: Long) {
        threadId = id
    }

    fun leave(id: Long) {
        if (threadId == id) threadId = null
    }
}
