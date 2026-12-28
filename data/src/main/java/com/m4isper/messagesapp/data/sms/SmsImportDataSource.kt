package com.m4isper.messagesapp.data.sms

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.util.Log
import com.m4isper.messagesapp.data.mms.MmsBackupImporter
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

private enum class ImportOutcome { IMPORTED, DUPLICATE, FAILED }

/**
 * Импорт SMS и MMS из локального бэкапа: входящие кладутся как INBOX, исходящие —
 * как SENT с тем же временем. Уже существующие записи (адрес + время + текст +
 * направление) пропускаются, поэтому повторный импорт файла идемпотентен.
 * MMS восстанавливаются вместе с текстом и вложениями из base64.
 */
@Inject
@SingleIn(AppScope::class)
class SmsImportDataSource(
    context: Context,
) {
    private val resolver: ContentResolver = context.contentResolver
    private val mmsImporter = MmsBackupImporter(context)

    fun importMessages(messages: List<BackupMessage>): ImportWriteResult {
        val existing = existingFingerprints()
        var imported = 0
        var duplicates = 0
        var failed = 0
        for (message in messages) {
            when (importOutcome(message, existing)) {
                ImportOutcome.IMPORTED -> imported++
                ImportOutcome.DUPLICATE -> duplicates++
                ImportOutcome.FAILED -> failed++
            }
        }
        return ImportWriteResult(imported = imported, duplicates = duplicates, failed = failed)
    }

    private fun importOutcome(
        message: BackupMessage,
        existing: MutableSet<String>,
    ): ImportOutcome {
        val key =
            if (message.isMms) {
                mmsImporter.fingerprint(message)
            } else {
                fingerprint(message.address, message.timestampMillis, message.outgoing, message.body)
            }
        return when {
            !existing.add(key) -> ImportOutcome.DUPLICATE
            message.isMms -> if (mmsImporter.insert(message)) ImportOutcome.IMPORTED else ImportOutcome.FAILED
            insertImported(message) -> ImportOutcome.IMPORTED
            else -> ImportOutcome.FAILED
        }
    }

    private fun existingFingerprints(): MutableSet<String> {
        val keys = mutableSetOf<String>()
        try {
            resolver
                .query(
                    SmsUris.SMS,
                    arrayOf(SmsColumns.ADDRESS, SmsColumns.DATE, SmsColumns.BODY, SmsColumns.TYPE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        keys +=
                            fingerprint(
                                address = cursor.getString(FINGERPRINT_ADDRESS).orEmpty(),
                                timestamp = cursor.getLong(FINGERPRINT_DATE),
                                outgoing = cursor.getInt(FINGERPRINT_TYPE) != SmsColumns.TYPE_INBOX,
                                body = cursor.getString(FINGERPRINT_BODY).orEmpty(),
                            )
                    }
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "Reading SMS for import dedupe is not allowed", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "SMS table is unavailable for import dedupe", e)
        }
        keys += mmsImporter.existingFingerprints()
        return keys
    }

    private fun insertImported(message: BackupMessage): Boolean {
        val values =
            ContentValues().apply {
                put(SmsColumns.ADDRESS, message.address)
                put(SmsColumns.BODY, message.body)
                put(SmsColumns.DATE, message.timestampMillis)
                put(SmsColumns.READ, if (message.read) 1 else 0)
                put(SmsColumns.SEEN, if (message.read) 1 else 0)
                put(SmsColumns.TYPE, if (message.outgoing) SmsColumns.TYPE_SENT else SmsColumns.TYPE_INBOX)
                if (message.outgoing) put(SmsColumns.DATE_SENT, message.timestampMillis)
            }
        return try {
            resolver.insert(SmsUris.SMS, values) != null
        } catch (e: SecurityException) {
            Log.w(TAG, "Importing an SMS is not allowed", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "SMS provider rejected an imported message", e)
            false
        }
    }

    private companion object {
        const val TAG = "SmsImportDataSource"
    }
}

private fun fingerprint(
    address: String,
    timestamp: Long,
    outgoing: Boolean,
    body: String,
): String = listOf(address, timestamp.toString(), outgoing.toString(), body).joinToString("\u0000")

private const val FINGERPRINT_ADDRESS = 0
private const val FINGERPRINT_DATE = 1
private const val FINGERPRINT_BODY = 2
private const val FINGERPRINT_TYPE = 3
