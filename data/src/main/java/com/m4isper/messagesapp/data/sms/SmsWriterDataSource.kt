package com.m4isper.messagesapp.data.sms

import android.content.ContentResolver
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

    fun markThreadRead(threadId: Long) {
        val args = arrayOf(threadId.toString())
        val values =
            ContentValues().apply {
                put(SmsColumns.READ, 1)
                put(SmsColumns.SEEN, 1)
            }
        // Без роли SMS-приложения по умолчанию запись в провайдер запрещена:
        // отметка не критична, диалог просто останется непрочитанным.
        markRead(SmsUris.SMS, values, args)
        markRead(SmsUris.MMS, values, args)
    }

    private fun markRead(
        table: Uri,
        values: ContentValues,
        args: Array<String>,
    ) {
        try {
            resolver.update(table, values, "${SmsColumns.THREAD_ID} = ? AND ${SmsColumns.READ} = 0", args)
        } catch (e: SecurityException) {
            Log.w(TAG, "Mark-read is not allowed for $table", e)
        }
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
