package com.m4isper.messagesapp.data.testing

import android.content.BroadcastReceiver
import android.os.Bundle

/**
 * Вызывает onReceive так, как это делает система: перед вызовом у приёмника есть
 * PendingResult с заданным кодом результата — без него setResultCode недоступен.
 * В публичном SDK методы PendingResult у BroadcastReceiver скрыты, поэтому вызов
 * идёт через reflection, как это делает сам Robolectric.
 */
fun <T : BroadcastReceiver> T.receiveWithResult(
    resultCode: Int,
    block: T.() -> Unit,
) {
    SET_PENDING_RESULT.invoke(this, createPendingResult(resultCode))
    try {
        block()
    } finally {
        getPendingResult()?.finish()
        SET_PENDING_RESULT.invoke(this, null)
    }
}

private val SET_PENDING_RESULT: java.lang.reflect.Method =
    BroadcastReceiver::class.java
        .getDeclaredMethod("setPendingResult", BroadcastReceiver.PendingResult::class.java)
        .apply { isAccessible = true }

private val GET_PENDING_RESULT: java.lang.reflect.Method =
    BroadcastReceiver::class.java
        .getDeclaredMethod("getPendingResult")
        .apply { isAccessible = true }

private val CREATE_PENDING_RESULT: java.lang.reflect.Method =
    Class
        .forName("org.robolectric.shadows.ShadowBroadcastPendingResult")
        .getDeclaredMethod(
            "create",
            Integer.TYPE,
            String::class.java,
            Bundle::class.java,
            Boolean::class.javaPrimitiveType,
        ).apply { isAccessible = true }

private fun createPendingResult(resultCode: Int): BroadcastReceiver.PendingResult =
    CREATE_PENDING_RESULT.invoke(null, resultCode, null, null, false) as BroadcastReceiver.PendingResult

private fun BroadcastReceiver.getPendingResult(): BroadcastReceiver.PendingResult? =
    GET_PENDING_RESULT.invoke(this) as BroadcastReceiver.PendingResult?
