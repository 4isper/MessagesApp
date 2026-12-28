package com.m4isper.messagesapp.data.sms

import android.content.Context
import android.content.SharedPreferences
import com.m4isper.messagesapp.domain.model.DeliveryState
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Отчёты о доставке SMS в приватных SharedPreferences: id SMS-строки провайдера →
 * состояние. Провайдер отчёт не хранит, поэтому он живёт локально. Состояние
 * читается синхронно и обновляется сразу при записи, а слушатель prefs ловит
 * записи от других экземпляров (например, из приёмника [SmsDeliveredReceiver]),
 * чтобы пузырь сообщения обновился без задержки.
 */
@Inject
@SingleIn(AppScope::class)
class SharedPrefsDeliveryStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    private val listener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null) {
                state.value = read()
            } else {
                applyChange(key)
            }
        }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    /** Известные отчёты по id SMS; поток обновляется при каждой записи. */
    val states: Flow<Map<Long, DeliveryState>> = state

    fun record(
        messageId: Long,
        delivery: DeliveryState,
    ) {
        if (!shouldRecordDelivery(state.value[messageId], delivery)) return
        state.value = state.value + (messageId to delivery)
        prefs.edit().putString(messageId.toString(), delivery.name).apply()
    }

    fun clear(messageId: Long) {
        if (messageId !in state.value) return
        state.value = state.value - messageId
        prefs.edit().remove(messageId.toString()).apply()
    }

    private fun applyChange(key: String) {
        val id = key.toLongOrNull() ?: return
        val delivery = deliveryOf(prefs.getString(key, null))
        state.value = if (delivery == null) state.value - id else state.value + (id to delivery)
    }

    private fun read(): Map<Long, DeliveryState> =
        prefs.all
            .mapNotNull { (key, value) ->
                val id = key.toLongOrNull() ?: return@mapNotNull null
                val delivery = deliveryOf(value as? String) ?: return@mapNotNull null
                id to delivery
            }.toMap()

    private fun deliveryOf(name: String?): DeliveryState? =
        name?.let { value -> DeliveryState.entries.firstOrNull { it.name == value } }

    private companion object {
        const val PREFS_NAME = "delivery"
    }
}

/**
 * Запись отчёта о доставке из приёмника без создания экземпляра стора:
 * приложение держит подписку на те же prefs и обновит поток через слушателя.
 */
internal fun writeDeliveryReport(
    context: Context,
    messageId: Long,
    delivery: DeliveryState,
) {
    val prefs = context.applicationContext.getSharedPreferences("delivery", Context.MODE_PRIVATE)
    val key = messageId.toString()
    val current =
        prefs
            .getString(key, null)
            ?.let { name -> DeliveryState.entries.firstOrNull { state -> state.name == name } }
    if (!shouldRecordDelivery(current, delivery)) return
    prefs.edit().putString(key, delivery.name).apply()
}

/**
 * Новый отчёт заменяет старый, кроме понижения статуса: ошибка доставки
 * (в том числе multipart) важнее успеха, а прочтение важнее доставки.
 */
private fun shouldRecordDelivery(
    current: DeliveryState?,
    next: DeliveryState,
): Boolean =
    when {
        current == next -> false
        current == DeliveryState.FAILED && next != DeliveryState.FAILED -> false
        current == DeliveryState.READ && next == DeliveryState.DELIVERED -> false
        else -> true
    }
