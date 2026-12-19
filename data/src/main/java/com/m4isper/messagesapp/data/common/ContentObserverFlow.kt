package com.m4isper.messagesapp.data.common

import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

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
            uris.forEach { unregisterContentObserver(observer) }
        }
    }.conflate()
