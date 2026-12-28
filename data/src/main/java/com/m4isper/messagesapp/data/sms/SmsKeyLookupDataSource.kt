package com.m4isper.messagesapp.data.sms

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.util.Log
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Загрузка сообщений по ключам `sms-<id>` / `mms-<id>` (избранное); новые сверху. */
@Inject
@SingleIn(AppScope::class)
class SmsKeyLookupDataSource(
    private val context: Context,
) {
    private val resolver: ContentResolver
        get() = context.contentResolver

    fun loadByKeys(keys: Set<String>): List<SearchMessageHit> {
        if (keys.isEmpty()) return emptyList()
        val hits = mutableListOf<SearchMessageHit>()
        val smsIds = idsOf(keys, SMS_KEY_PREFIX)
        val mmsIds = idsOf(keys, MMS_KEY_PREFIX)
        if (smsIds.isNotEmpty()) loadSms(smsIds, hits)
        if (mmsIds.isNotEmpty()) loadMms(mmsIds, hits)
        return hits
            .sortedWith(compareByDescending<SearchMessageHit> { it.timestampMillis }.thenByDescending { it.messageKey })
    }

    private fun loadSms(
        ids: List<Long>,
        into: MutableList<SearchMessageHit>,
    ) {
        val (selection, args) = idSelection(ids)
        query(
            uri = SmsUris.SMS,
            projection =
                arrayOf(
                    SmsColumns.ID,
                    SmsColumns.THREAD_ID,
                    SmsColumns.ADDRESS,
                    SmsColumns.BODY,
                    SmsColumns.DATE,
                ),
            selection = selection,
            args = args,
        ) { cursor ->
            while (cursor.moveToNext()) {
                into +=
                    SearchMessageHit(
                        threadId = cursor.number(SmsColumns.THREAD_ID),
                        messageKey = "$SMS_KEY_PREFIX${cursor.number(SmsColumns.ID)}",
                        address = cursor.text(SmsColumns.ADDRESS),
                        body = cursor.text(SmsColumns.BODY),
                        timestampMillis = cursor.number(SmsColumns.DATE),
                    )
            }
        }
    }

    private fun loadMms(
        ids: List<Long>,
        into: MutableList<SearchMessageHit>,
    ) {
        val (selection, args) = idSelection(ids)
        query(
            uri = SmsUris.MMS,
            projection =
                arrayOf(
                    SmsColumns.ID,
                    SmsColumns.THREAD_ID,
                    SmsColumns.DATE,
                    SmsColumns.MMS_MESSAGE_BOX,
                    SmsColumns.MMS_SUBJECT,
                ),
            selection = selection,
            args = args,
        ) { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.number(SmsColumns.ID)
                if (id <= 0) continue
                val box = cursor.number(SmsColumns.MMS_MESSAGE_BOX).toInt()
                val subject = cursor.text(SmsColumns.MMS_SUBJECT)
                val flags = loadMmsAttachmentFlags(resolver, id)
                into +=
                    SearchMessageHit(
                        threadId = cursor.number(SmsColumns.THREAD_ID),
                        messageKey = "$MMS_KEY_PREFIX$id",
                        address = mmsAddress(id, box),
                        body = mergeSubjectAndText(subject, mmsText(id)),
                        timestampMillis = cursor.number(SmsColumns.DATE) * MILLIS_PER_SECOND,
                        isMms = true,
                        hasAttachment = flags.hasAttachment,
                        hasPhoto = flags.hasPhoto,
                    )
            }
        }
    }

    private fun query(
        uri: Uri,
        projection: Array<String>,
        selection: String?,
        args: Array<String>?,
        onCursor: (Cursor) -> Unit,
    ) {
        try {
            resolver.query(uri, projection, selection, args, null)?.use(onCursor)
        } catch (e: SecurityException) {
            Log.w(TAG, "Message table $uri is not allowed", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Message table $uri is unavailable", e)
        }
    }

    private fun mmsText(mmsId: Long): String {
        val parts = mutableListOf<String>()
        query(
            uri = SmsUris.MMS_PART,
            projection = arrayOf(PART_TEXT),
            selection = "$PART_MID = ? AND $PART_CT LIKE 'text/%'",
            args = arrayOf(mmsId.toString()),
        ) { cursor ->
            while (cursor.moveToNext()) {
                cursor
                    .text(PART_TEXT)
                    .trim()
                    .takeIf { it.isNotEmpty() }
                    ?.let(parts::add)
            }
        }
        return parts.joinToString(separator = "\n")
    }

    private fun mmsAddress(
        mmsId: Long,
        box: Int,
    ): String {
        val preferredType = if (box == SmsColumns.MMS_BOX_INBOX) MMS_ADDR_FROM else MMS_ADDR_TO
        val addresses = mutableListOf<Pair<Int, String>>()
        query(
            uri = SmsUris.mmsAddr(mmsId),
            projection = arrayOf(MMS_ADDR_ADDRESS, MMS_ADDR_TYPE),
            selection = null,
            args = null,
        ) { cursor ->
            while (cursor.moveToNext()) {
                val address = cursor.text(MMS_ADDR_ADDRESS)
                if (address.isNotBlank()) {
                    addresses += cursor.number(MMS_ADDR_TYPE).toInt() to address
                }
            }
        }
        return addresses.firstOrNull { it.first == preferredType }?.second
            ?: addresses.firstOrNull()?.second.orEmpty()
    }

    private fun idSelection(ids: List<Long>): Pair<String, Array<String>> {
        val placeholders = List(ids.size) { "?" }.joinToString(separator = ",")
        return "${SmsColumns.ID} IN ($placeholders)" to ids.map(Long::toString).toTypedArray()
    }

    private fun idsOf(
        keys: Set<String>,
        prefix: String,
    ): List<Long> =
        keys
            .mapNotNull { key -> key.takeIf { it.startsWith(prefix) }?.removePrefix(prefix)?.toLongOrNull() }
            .filter { id -> id > 0 }
            .distinct()

    private fun Cursor.text(column: String): String {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getString(index).orEmpty() else ""
    }

    private fun Cursor.number(column: String): Long {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getLong(index) else 0L
    }

    private fun mergeSubjectAndText(
        subject: String,
        text: String,
    ): String =
        listOf(subject.trim(), text.trim())
            .filter { it.isNotEmpty() }
            .joinToString(separator = "\n")

    private companion object {
        const val TAG = "SmsKeyLookupDataSource"
        const val SMS_KEY_PREFIX = "sms-"
        const val MMS_KEY_PREFIX = "mms-"
        const val PART_MID = "mid"
        const val PART_CT = "ct"
        const val PART_TEXT = "text"
        const val MMS_ADDR_ADDRESS = "address"
        const val MMS_ADDR_TYPE = "type"
        const val MMS_ADDR_FROM = 137
        const val MMS_ADDR_TO = 151
        const val MILLIS_PER_SECOND = 1000L
    }
}
