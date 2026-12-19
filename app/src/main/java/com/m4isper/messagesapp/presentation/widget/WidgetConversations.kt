package com.m4isper.messagesapp.presentation.widget

import android.content.Context
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.ConversationSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * Снимок списка диалогов для виджета.
 *
 * Glance-сессия живёт в процессе приложения, но когда приложение в фоне, система
 * откладывает уведомления ContentObserver, и подписка композиции на провайдер
 * обновляла бы виджет с задержкой в несколько секунд. Поэтому композиция читает
 * только этот снимок, а свежий список публикуют те, у кого он уже на руках:
 * приёмник входящих SMS, действия из уведомлений, интерфейс приложения и задача
 * JobScheduler по изменению SMS-провайдера.
 */
internal object WidgetConversations {
    private val state = MutableStateFlow<List<ConversationSummary>?>(null)

    val conversations: StateFlow<List<ConversationSummary>?> = state.asStateFlow()

    /** Публикует снимок; true — если он отличается от предыдущего. */
    fun publish(active: List<ConversationSummary>): Boolean {
        if (state.value == active) return false
        state.value = active
        return true
    }

    /** Читает актуальный список из репозитория; ошибки чтения дают пустой список. */
    suspend fun load(context: Context): List<ConversationSummary> {
        val graph = (context.applicationContext as? MessagesApplication)?.appGraph
        return runCatching { graph?.observeConversationList()?.first()?.active }
            .getOrNull()
            .orEmpty()
    }

    /** Читает актуальный список и сразу публикует его виджету. */
    suspend fun refresh(context: Context): List<ConversationSummary> {
        val active = load(context)
        publish(active)
        return active
    }
}
