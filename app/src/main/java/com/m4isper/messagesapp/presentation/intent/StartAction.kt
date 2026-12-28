package com.m4isper.messagesapp.presentation.intent

import android.content.Intent
import android.net.Uri
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.shortcuts.ConversationShortcuts

/** Запуск приложения из системы: действие и его порядковый номер. */
data class StartRequest(
    val id: Long,
    val action: StartAction,
)

sealed interface StartAction {
    data object List : StartAction

    /** Ярлык «Новое сообщение»: открыть лист нового сообщения поверх списка. */
    data object NewMessage : StartAction

    /** Ярлык «Архив»: открыть экран архива. */
    data object Archive : StartAction

    /** Ярлык «Избранное»: открыть избранные сообщения. */
    data object Starred : StartAction

    /** Уведомление о резервной копии: открыть настройки → «Хранилище». */
    data object Storage : StartAction

    /** Открыть диалог: существующий по [threadId] или новый по [address]. */
    data class OpenChat(
        val threadId: Long? = null,
        val address: String? = null,
        val title: String = "",
        val contactId: Long? = null,
        /** Текст из `sms_body`: подмешивается в черновик нового сообщения. */
        val prefill: String? = null,
    ) : StartAction

    /** «Поделиться текстом» из другого приложения: лист нового сообщения с этим текстом. */
    data class ShareText(
        val text: String,
    ) : StartAction
}

/** Действия сверх системных: ярлыки и виджет. */
const val ACTION_OPEN_CHAT = "com.m4isper.messagesapp.action.OPEN_CHAT"

const val ACTION_NEW_MESSAGE = "com.m4isper.messagesapp.action.NEW_MESSAGE"

const val ACTION_SHOW_ARCHIVE = "com.m4isper.messagesapp.action.SHOW_ARCHIVE"

const val ACTION_SHOW_STARRED = "com.m4isper.messagesapp.action.SHOW_STARRED"

const val ACTION_SHOW_STORAGE = "com.m4isper.messagesapp.action.SHOW_STORAGE"

private val SMS_SCHEMES = setOf("sms", "smsto", "mms", "mmsto")

/**
 * Разбирает Intent запуска: тап по уведомлению (EXTRA_THREAD_ID), ярлык или
 * виджет (EXTRA_THREAD_ID + ACTION_OPEN_CHAT), статический ярлык и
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
        intent.action == ACTION_NEW_MESSAGE -> StartAction.NewMessage
        intent.action == ACTION_SHOW_ARCHIVE -> StartAction.Archive
        intent.action == ACTION_SHOW_STARRED -> StartAction.Starred
        intent.action == ACTION_SHOW_STORAGE -> StartAction.Storage
        intent.action == Intent.ACTION_SEND -> shareActionOf(intent)
        intent.action == Intent.ACTION_SENDTO ->
            smsAddressOf(intent.data)?.let { address ->
                StartAction.OpenChat(
                    threadId = null,
                    address = address,
                    title = address,
                    prefill = smsBodyOf(intent),
                )
            } ?: StartAction.List
        else -> StartAction.List
    }
}

/**
 * «Поделиться»: из Direct Share система добавляет id ярлыка диалога — открываем
 * этот диалог с текстом в черновике; из обычного меню — лист нового сообщения.
 */
private fun shareActionOf(intent: Intent): StartAction {
    val text = shareTextOf(intent)
    val shortcutThreadId = ConversationShortcuts.threadIdOf(intent.getStringExtra(EXTRA_SHORTCUT_ID))
    return when {
        shortcutThreadId != null -> StartAction.OpenChat(threadId = shortcutThreadId, prefill = text)
        text != null -> StartAction.ShareText(text)
        else -> StartAction.List
    }
}

/** `Intent.EXTRA_SHORTCUT_ID`: id ярлыка, выбранного в системном меню «Поделиться». */
private const val EXTRA_SHORTCUT_ID = "android.intent.extra.shortcut.ID"

private fun shareTextOf(intent: Intent): String? {
    val plainText = intent.type?.startsWith("text/plain") == true
    return if (plainText) {
        intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()?.takeIf {
            it.isNotEmpty()
        }
    } else {
        null
    }
}

private fun smsBodyOf(intent: Intent): String? =
    intent.getStringExtra(EXTRA_SMS_BODY)?.trim()?.takeIf { it.isNotEmpty() }

private const val EXTRA_SMS_BODY = "sms_body"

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
