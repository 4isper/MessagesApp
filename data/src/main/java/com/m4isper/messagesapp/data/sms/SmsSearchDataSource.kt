package com.m4isper.messagesapp.data.sms

import android.content.ContentResolver
import android.content.Context
import android.util.Log
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Поиск по тексту SMS и выгрузка сообщений для локального JSON-бэкапа. */
@Inject
@SingleIn(AppScope::class)
class SmsSearchDataSource(
    private val context: Context,
) {
    private val resolver: ContentResolver
        get() = context.contentResolver

    /** Поиск по тексту SMS во всех ветках; новые сверху, не больше [limit] совпадений. */
    fun searchSms(
        query: String,
        limit: Int,
    ): List<SearchMessageHit> {
        val pattern = "%${query.escapeSqlLike()}%"
        val projection =
            arrayOf(
                SmsColumns.ID,
                SmsColumns.THREAD_ID,
                SmsColumns.ADDRESS,
                SmsColumns.BODY,
                SmsColumns.DATE,
                SmsColumns.TYPE,
            )
        val hits = mutableListOf<SearchMessageHit>()
        try {
            resolver
                .query(
                    SmsUris.SMS,
                    projection,
                    "${SmsColumns.BODY} LIKE ? ESCAPE '\\'",
                    arrayOf(pattern),
                    "${SmsColumns.DATE} DESC, ${SmsColumns.ID} DESC",
                )?.use { cursor ->
                    while (cursor.moveToNext() && hits.size < limit) {
                        hits +=
                            SearchMessageHit(
                                threadId = cursor.getLong(THREAD_ID_COLUMN),
                                messageKey = "sms-${cursor.getLong(ID_COLUMN)}",
                                address = cursor.getString(ADDRESS_COLUMN).orEmpty(),
                                body = cursor.getString(BODY_COLUMN).orEmpty(),
                                timestampMillis = cursor.getLong(DATE_COLUMN),
                            )
                    }
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "Message search is not allowed", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Message search failed", e)
        }
        return hits
    }

    /** Все SMS для локального экспорта: без MMS-вложений, только текстовые поля. */
    fun loadBackupMessages(): List<BackupMessage> {
        val projection =
            arrayOf(
                SmsColumns.ADDRESS,
                SmsColumns.BODY,
                SmsColumns.DATE,
                SmsColumns.TYPE,
                SmsColumns.READ,
            )
        val messages = mutableListOf<BackupMessage>()
        try {
            resolver
                .query(
                    SmsUris.SMS,
                    projection,
                    null,
                    null,
                    "${SmsColumns.DATE} ASC, ${SmsColumns.ID} ASC",
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        messages +=
                            BackupMessage(
                                address = cursor.getString(BACKUP_ADDRESS_COLUMN).orEmpty(),
                                body = cursor.getString(BACKUP_BODY_COLUMN).orEmpty(),
                                timestampMillis = cursor.getLong(BACKUP_DATE_COLUMN),
                                outgoing = cursor.getInt(BACKUP_TYPE_COLUMN) != SmsColumns.TYPE_INBOX,
                                read = cursor.getInt(BACKUP_READ_COLUMN) != 0,
                            )
                    }
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "Backup export is not allowed", e)
        }
        return messages
    }

    private fun String.escapeSqlLike(): String =
        buildString {
            for (ch in this@escapeSqlLike) {
                when (ch) {
                    '\\', '%', '_' -> append('\\').append(ch)
                    else -> append(ch)
                }
            }
        }

    private companion object {
        const val ID_COLUMN = 0
        const val THREAD_ID_COLUMN = 1
        const val ADDRESS_COLUMN = 2
        const val BODY_COLUMN = 3
        const val DATE_COLUMN = 4
        const val BACKUP_ADDRESS_COLUMN = 0
        const val BACKUP_BODY_COLUMN = 1
        const val BACKUP_DATE_COLUMN = 2
        const val BACKUP_TYPE_COLUMN = 3
        const val BACKUP_READ_COLUMN = 4
        const val TAG = "SmsSearchDataSource"
    }
}
