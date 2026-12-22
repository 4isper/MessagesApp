package com.m4isper.messagesapp.data.mms

import android.content.Context
import android.content.SharedPreferences
import com.m4isper.messagesapp.domain.model.DeliveryState
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Отчёты о доставке и прочтении отправленных MMS: id строки `content://mms` →
 * состояние (DELIVERED или READ). Провайдер отчёты не хранит, поэтому они
 * живут в приватных prefs; поток обновляется сразу, чтобы пузырь и детали
 * сообщения обновлялись без задержки.
 */
@Inject
@SingleIn(AppScope::class)
class SharedPrefsMmsReportStore(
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

    /** Известные отчёты по id MMS-строки; поток обновляется при каждой записи. */
    val states: Flow<Map<Long, DeliveryState>> = state

    fun record(
        mmsId: Long,
        delivery: DeliveryState,
    ) {
        val current = state.value[mmsId]
        if (current == delivery || !isUpgrade(current, delivery)) return
        state.value = state.value + (mmsId to delivery)
        prefs.edit().putString(mmsId.toString(), delivery.name).apply()
    }

    fun clear(mmsId: Long) {
        if (mmsId !in state.value) return
        state.value = state.value - mmsId
        prefs.edit().remove(mmsId.toString()).apply()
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

    private fun isUpgrade(
        current: DeliveryState?,
        next: DeliveryState,
    ): Boolean =
        when (current) {
            null -> true
            DeliveryState.READ -> next == DeliveryState.READ
            DeliveryState.DELIVERED -> next == DeliveryState.READ || next == DeliveryState.DELIVERED
            DeliveryState.FAILED -> false
        }

    private companion object {
        const val PREFS_NAME = "mms_reports"
    }
}
