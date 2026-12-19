package com.m4isper.messagesapp.presentation.intent

import android.content.Intent
import android.net.Uri
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier

/** Запуск приложения из системы: действие и его порядковый номер. */
data class StartRequest(
    val id: Long,
    val action: StartAction,
)

sealed interface StartAction {
    data object List : StartAction

    /** Открыть диалог: существующий по [threadId] или новый по [address]. */
    data class OpenChat(
        val threadId: Long? = null,
        val address: String? = null,
        val title: String = "",
        val contactId: Long? = null,
    ) : StartAction
}

private val SMS_SCHEMES = setOf("sms", "smsto", "mms", "mmsto")

/**
 * Разбирает Intent запуска: тап по уведомлению (EXTRA_THREAD_ID) или
 * SENDTO `sms:`/`smsto:` из другого приложения (например, из «Контактов»).
 */
fun startActionOf(intent: Intent?): StartAction {
    if (intent == null) return StartAction.List
    val threadId = intent.getLongExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, -1L).takeIf { it > 0 }
    return when {
        threadId != null ->
            StartAction.OpenChat(
                threadId = threadId,
                address = intent.getStringExtra(IncomingSmsNotifier.EXTRA_ADDRESS),
                title = intent.getStringExtra(IncomingSmsNotifier.EXTRA_TITLE).orEmpty(),
                contactId = intent.getLongExtra(IncomingSmsNotifier.EXTRA_CONTACT_ID, -1L).takeIf { it > 0 },
            )
        intent.action == Intent.ACTION_SENDTO ->
            smsAddressOf(intent.data)?.let { address ->
                StartAction.OpenChat(threadId = null, address = address, title = address)
            } ?: StartAction.List
        else -> StartAction.List
    }
}

private fun smsAddressOf(data: Uri?): String? {
    val scheme = data?.scheme?.lowercase()
    if (data == null || scheme !in SMS_SCHEMES) return null
    val raw = data.schemeSpecificPart.orEmpty().substringBefore('?')
    // Несколько получателей через запятую: для нового диалога берём первого.
    return Uri
        .decode(raw)
        .substringBefore(',')
        .trim()
        .takeIf { it.isNotBlank() }
}
