package com.m4isper.messagesapp.presentation.incoming

import com.m4isper.messagesapp.domain.model.AutoRetry
import com.m4isper.messagesapp.domain.repository.AutoRetryStore
import com.m4isper.messagesapp.domain.repository.SettingsStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.first

/**
 * Автоповтор неудачной отправки: после каждого сбоя SMS/MMS планирует следующую
 * попытку по будильнику, пока не исчерпаны три попытки или настройка выключена.
 * Счётчик попыток хранится по ключу сообщения и сбрасывается при успехе.
 */
@Inject
@SingleIn(AppScope::class)
class FailedSendAutoRetry(
    private val settingsStore: SettingsStore,
    private val store: AutoRetryStore,
    private val alarmScheduler: AutoRetryAlarmScheduler,
) {
    /**
     * Планирует очередную попытку после сбоя отправки. Возвращает `true`, если
     * будильник поставлен; `false` — автоповтор выключен или попытки исчерпаны.
     */
    suspend fun scheduleNext(
        threadId: Long,
        messageId: Long,
        isMms: Boolean,
    ): Boolean {
        val enabled = settingsStore.observeSettings().first().autoRetryFailed
        if (!enabled) return false
        val key = AutoRetry.messageKey(messageId, isMms)
        val delay = AutoRetry.delayFor(store.recordAttempt(key))
        if (delay <= 0L) {
            store.clear(key)
        } else {
            alarmScheduler.schedule(threadId, messageId, isMms, delay)
        }
        return delay > 0L
    }

    /** Сообщение отправлено или исчезло: забываем счётчик и снимаем возможный будильник. */
    fun clear(
        messageId: Long,
        isMms: Boolean,
    ) {
        store.clear(AutoRetry.messageKey(messageId, isMms))
        alarmScheduler.cancel(messageId, isMms)
    }
}
