package com.m4isper.messagesapp.data.common

import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce

/** Пауза, за которую серия onChange одного действия схлопывается в одну загрузку. */
internal const val PROVIDER_QUIET_MILLIS = 50L

/**
 * Поток изменений провайдера: эмитит сразу при подписке и затем на каждый
 * onChange любого из [uris]. Лишние срабатывания схлопываются через conflate.
 */
internal fun android.content.ContentResolver.observeUris(vararg uris: Uri): Flow<Unit> =
    callbackFlow {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    trySend(Unit)
                }
            }
        uris.forEach { registerContentObserver(it, true, observer) }
        trySend(Unit)
        awaitClose {
            unregisterContentObserver(observer)
        }
    }.conflate()

/**
 * Схлопывает лавину onChange от провайдера: первое событие проходит сразу,
 * следующие ждут паузы [quietMillis] и заменяются самым свежим. Одно действие
 * (вставка SMS, отметка о прочтении) меняет несколько таблиц и шлёт несколько
 * onChange подряд — без этого список и чат перезагружались по 6–13 раз.
 */
@OptIn(FlowPreview::class)
internal fun <T> Flow<T>.debounceProviderChanges(quietMillis: Long): Flow<T> {
    var first = true
    return debounce { emitted ->
        if (first) {
            first = false
            0L
        } else {
            quietMillis
        }
    }
}
