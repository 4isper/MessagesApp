package com.m4isper.messagesapp.data.sms

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.util.Log
import com.m4isper.messagesapp.domain.model.MessageStatus
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Запись, только что вставленная в провайдер: её uri и id диалога. */
data class InsertedMessage(
    val messageUri: Uri,
    val threadId: Long,
)

/**
 * Запись SMS в системный провайдер: исходящие, входящие, статусы и отметка
 * о прочтении. Все методы блокирующие: вызывающий сам отвечает за Dispatchers.IO.
 */
@Inject
@SingleIn(AppScope::class)
class SmsWriterDataSource(
    private val context: Context,
) {
    private val resolver: ContentResolver
        get() = context.contentResolver

    /**
     * Отмечает ветку прочитанной в провайдере. `false` — провайдер запретил
     * запись (приложение не SMS-приложение по умолчанию): отметка хранится локально.
     */
    fun markThreadRead(threadId: Long): Boolean {
        val args = arrayOf(threadId.toString())
        val values =
            ContentValues().apply {
                put(SmsColumns.READ, 1)
                put(SmsColumns.SEEN, 1)
            }
        val sms = markRead(SmsUris.SMS, values, args)
        val mms = markRead(SmsUris.MMS, values, args)
        return sms && mms
    }

    private fun markRead(
        table: Uri,
        values: ContentValues,
        args: Array<String>,
    ): Boolean =
        try {
            resolver.update(table, values, "${SmsColumns.THREAD_ID} = ? AND ${SmsColumns.READ} = 0", args)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Mark-read is not allowed for $table", e)
            false
        }

    /**
     * Кладёт исходящее SMS в outbox. Для нового номера провайдер сам создаёт
     * ветку. Бросает SecurityException, если приложение не является
     * SMS-приложением по умолчанию.
     */
    fun insertOutbox(
        threadId: Long?,
        address: String,
        body: String,
    ): InsertedMessage {
        val values =
            ContentValues().apply {
                put(SmsColumns.ADDRESS, address)
                put(SmsColumns.BODY, body)
                put(SmsColumns.DATE, System.currentTimeMillis())
                put(SmsColumns.READ, 1)
                put(SmsColumns.SEEN, 1)
                put(SmsColumns.TYPE, SmsColumns.TYPE_OUTBOX)
                if (threadId != null && threadId > 0) put(SmsColumns.THREAD_ID, threadId)
            }
        val uri =
            resolver.insert(SmsUris.SMS, values)
                ?: throw IllegalStateException("SMS provider returned no uri for outbox message")
        val resolvedThreadId =
            readThreadId(uri) ?: threadId ?: throw IllegalStateException("SMS provider returned no thread id")
        return InsertedMessage(messageUri = uri, threadId = resolvedThreadId)
    }

    /** Меняет тип и статус исходящего сообщения по итогу отправки. */
    fun updateMessageStatus(
        messageUri: Uri,
        status: MessageStatus,
    ) {
        val values =
            ContentValues().apply {
                when (status) {
                    MessageStatus.SENT -> {
                        put(SmsColumns.TYPE, SmsColumns.TYPE_SENT)
                        put(SmsColumns.STATUS, SmsColumns.STATUS_NONE)
                    }
                    MessageStatus.FAILED -> {
                        put(SmsColumns.TYPE, SmsColumns.TYPE_FAILED)
                        put(SmsColumns.STATUS, SmsColumns.STATUS_FAILED)
                    }
                    else -> return
                }
            }
        resolver.update(messageUri, values, null, null)
    }

    /**
     * Возвращает неотправленное сообщение в outbox для повторной попытки:
     * та же строка провайдера, без дубля в переписке.
     */
    fun markOutbox(messageId: Long): Uri {
        val uri = ContentUris.withAppendedId(SmsUris.SMS, messageId)
        val values =
            ContentValues().apply {
                put(SmsColumns.TYPE, SmsColumns.TYPE_OUTBOX)
                put(SmsColumns.STATUS, SmsColumns.STATUS_PENDING)
            }
        val updated = resolver.update(uri, values, null, null)
        if (updated == 0) throw IllegalStateException("Message $messageId is not in the SMS provider")
        return uri
    }

    /**
     * Возвращает диалогу непрочитанность: последнее сообщение SMS (или MMS,
     * если SMS в ветке нет) помечается read=0. false — запись не удалась.
     */
    fun markThreadUnread(threadId: Long): Boolean {
        val args = arrayOf(threadId.toString())
        return try {
            val target =
                latestMessageUri(resolver, SmsUris.SMS, args) ?: latestMessageUri(resolver, SmsUris.MMS, args)
                    ?: return false
            resolver.update(target, ContentValues().apply { put(SmsColumns.READ, 0) }, null, null) > 0
        } catch (e: SecurityException) {
            Log.w(TAG, "Mark thread $threadId unread is not allowed", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Mark thread $threadId unread failed", e)
            false
        }
    }

    /** Удаляет одно сообщение; false, если провайдер не позволил запись. */
    fun deleteMessage(
        messageId: Long,
        isMms: Boolean,
    ): Boolean =
        try {
            val table = if (isMms) SmsUris.MMS else SmsUris.SMS
            resolver.delete(ContentUris.withAppendedId(table, messageId), null, null)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Delete message $messageId is not allowed", e)
            false
        }

    /** Удаляет ветку вместе с сообщениями; false, если провайдер не позволил запись. */
    fun deleteThread(threadId: Long): Boolean {
        val args = arrayOf(threadId.toString())
        return try {
            // Провайдер удаляет ветку вместе с сообщениями; остатки чистим явно,
            // чтобы не зависеть от реализации конкретного устройства.
            resolver.delete(SmsUris.thread(threadId), null, null)
            resolver.delete(SmsUris.SMS, "${SmsColumns.THREAD_ID} = ?", args)
            deleteMmsInThread(args)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Delete thread $threadId is not allowed", e)
            false
        }
    }

    private fun deleteMmsInThread(args: Array<String>) {
        try {
            resolver.delete(SmsUris.MMS, "${SmsColumns.THREAD_ID} = ?", args)
        } catch (e: SecurityException) {
            Log.w(TAG, "MMS rows of the thread are not deleted", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "MMS table is unavailable on this device", e)
        }
    }

    /** Записывает входящее в inbox; возвращает id диалога или null при сбое. */
    fun insertInbox(
        address: String,
        body: String,
        timestampMillis: Long,
        subscriptionId: Int?,
    ): Long? {
        val values =
            ContentValues().apply {
                put(SmsColumns.ADDRESS, address)
                put(SmsColumns.BODY, body)
                put(SmsColumns.DATE, timestampMillis)
                put(SmsColumns.READ, 0)
                put(SmsColumns.SEEN, 0)
                put(SmsColumns.TYPE, SmsColumns.TYPE_INBOX)
                if (subscriptionId != null && subscriptionId >= 0) put(SmsColumns.SUB_ID, subscriptionId)
            }
        val uri = resolver.insert(SmsUris.SMS, values) ?: return null
        return readThreadId(uri)
    }

    private fun readThreadId(messageUri: Uri): Long? =
        resolver.query(messageUri, arrayOf(SmsColumns.THREAD_ID), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else null
        }

    private companion object {
        const val TAG = "SmsWriterDataSource"
    }
}

private fun latestMessageUri(
    resolver: ContentResolver,
    table: Uri,
    args: Array<String>,
): Uri? =
    resolver
        .query(table, arrayOf(SmsColumns.ID), "${SmsColumns.THREAD_ID} = ?", args, "${SmsColumns.DATE} DESC")
        ?.use { cursor ->
            if (cursor.moveToFirst()) ContentUris.withAppendedId(table, cursor.getLong(0)) else null
        }
