package com.m4isper.messagesapp.presentation.widget

import android.content.Context
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.settings.withAppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.util.Locale

/** Снимок для виджета: диалоги и подписи на языке приложения. */
internal data class WidgetSnapshot(
    val active: List<ConversationSummary>,
    val strings: WidgetStrings,
    val locale: Locale,
    /** Включён замок приложения: содержимое диалогов в виджете не показывается. */
    val locked: Boolean = false,
)

/**
 * Снимок списка диалогов для виджета.
 *
 * Glance-сессия живёт в процессе приложения, но когда приложение в фоне, система
 * откладывает уведомления ContentObserver, и подписка композиции на провайдер
 * обновляла бы виджет с задержкой в несколько секунд. Поэтому композиция читает
 * только этот снимок, а свежий список и подписи на языке приложения публикуют те,
 * у кого они уже на руках: приёмник входящих SMS, действия из уведомлений,
 * интерфейс приложения и задача JobScheduler по изменению SMS-провайдера.
 */
internal object WidgetConversations {
    private val state = MutableStateFlow<WidgetSnapshot?>(null)

    val snapshot: StateFlow<WidgetSnapshot?> = state.asStateFlow()

    /** Публикует снимок; true — если он отличается от предыдущего. */
    fun publish(
        context: Context,
        active: List<ConversationSummary>,
        locked: Boolean = false,
    ): Boolean {
        val localized = context.withAppLanguage()
        val next =
            WidgetSnapshot(
                active = active,
                strings = widgetStrings(localized),
                locale = localized.resources.configuration.locales[0],
                locked = locked,
            )
        if (state.value == next) return false
        state.value = next
        return true
    }

    /** Читает актуальный список из репозитория; ошибки чтения дают пустой список. */
    suspend fun load(context: Context): List<ConversationSummary> {
        val graph = (context.applicationContext as? MessagesApplication)?.appGraph
        return runCatching { graph?.observeConversationList?.loadFresh()?.active }
            .getOrNull()
            .orEmpty()
    }

    /** Включён ли замок приложения: виджету и ярлыкам нельзя светить переписку. */
    suspend fun isLocked(context: Context): Boolean {
        val graph = (context.applicationContext as? MessagesApplication)?.appGraph
        return runCatching { graph?.observeSecurity()?.first()?.appLockEnabled }.getOrNull() ?: false
    }

    /** Читает актуальный список и сразу публикует его виджету. */
    suspend fun refresh(context: Context): List<ConversationSummary> {
        val active = load(context)
        publish(context, active, locked = isLocked(context))
        return active
    }
}
