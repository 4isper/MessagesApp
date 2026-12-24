package com.m4isper.messagesapp.data.storage

import android.content.ContentResolver
import android.content.ContentUris
import android.database.Cursor
import android.net.Uri
import android.util.Log
import com.m4isper.messagesapp.data.sms.SmsColumns
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.domain.model.StorageUsage
import com.m4isper.messagesapp.domain.model.ThreadStorage
import java.io.InputStream

/** Читает статистику по SMS/MMS из Telephony-провайдера и чистит вложения или все сообщения. */
internal class StorageDataSource(
    private val resolver: ContentResolver,
) {
    private data class MmsUsage(
        val count: Int,
        val attachmentCount: Int,
        val attachmentBytes: Long,
        val countsByThread: Map<Long, Int>,
        val attachmentsByThread: Map<Long, Pair<Int, Long>>,
    )

    fun loadUsage(): StorageUsage {
        val smsByThread = loadSmsCounts()
        val mms = loadMmsUsage()
        val threads =
            (smsByThread.keys + mms.countsByThread.keys).map { threadId ->
                val (count, bytes) = mms.attachmentsByThread[threadId] ?: (0 to 0L)
                ThreadStorage(
                    threadId = threadId,
                    smsCount = smsByThread[threadId] ?: 0,
                    mmsCount = mms.countsByThread[threadId] ?: 0,
                    attachmentCount = count,
                    attachmentBytes = bytes,
                )
            }
        return StorageUsage(
            smsCount = smsByThread.values.sum(),
            mmsCount = mms.count,
            attachmentCount = mms.attachmentCount,
            attachmentBytes = mms.attachmentBytes,
            threads = threads,
        )
    }

    private fun loadSmsCounts(): Map<Long, Int> {
        val counts = mutableMapOf<Long, Int>()
        querySafely(SmsUris.SMS, arrayOf(SmsColumns.THREAD_ID)) { cursor ->
            while (cursor.moveToNext()) {
                val threadId = cursor.getLong(0)
                counts[threadId] = (counts[threadId] ?: 0) + 1
            }
        }
        return counts
    }

    private fun loadMmsUsage(): MmsUsage {
        val counts = mutableMapOf<Long, Int>()
        val mmsRows = mutableListOf<Pair<Long, Long>>()
        querySafely(SmsUris.MMS, arrayOf(SmsColumns.ID, SmsColumns.THREAD_ID)) { cursor ->
            while (cursor.moveToNext()) {
                val mmsId = cursor.getLong(0)
                val threadId = cursor.getLong(1)
                counts[threadId] = (counts[threadId] ?: 0) + 1
                if (mmsId > 0L) mmsRows += mmsId to threadId
            }
        }
        val attachments = mutableMapOf<Long, Pair<Int, Long>>()
        var attachmentCount = 0
        var attachmentBytes = 0L
        mmsRows.forEach { (mmsId, threadId) ->
            val (count, bytes) = attachmentUsage(mmsId)
            if (count > 0) {
                attachmentCount += count
                attachmentBytes += bytes
                val (oldCount, oldBytes) = attachments[threadId] ?: (0 to 0L)
                attachments[threadId] = (oldCount + count) to (oldBytes + bytes)
            }
        }
        return MmsUsage(
            count = counts.values.sum(),
            attachmentCount = attachmentCount,
            attachmentBytes = attachmentBytes,
            countsByThread = counts,
            attachmentsByThread = attachments,
        )
    }

    private fun attachmentUsage(mmsId: Long): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        querySafely(
            SmsUris.MMS_PART,
            arrayOf(SmsColumns.ID, PART_CT),
            selection = "$PART_MID = ?",
            args = arrayOf(mmsId.toString()),
        ) { cursor ->
            while (cursor.moveToNext()) {
                val contentType = cursor.getString(1).orEmpty()
                if (contentType.startsWith("text/")) continue
                count++
                bytes += partSize(cursor.getLong(0))
            }
        }
        return count to bytes
    }

    private fun partSize(partId: Long): Long {
        val uri = ContentUris.withAppendedId(SmsUris.MMS_PART, partId)
        return runCatching { resolver.openInputStream(uri)?.use(::streamSize) ?: 0L }.getOrDefault(0L)
    }

    private fun streamSize(stream: InputStream): Long {
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
        }
        return total
    }

    fun deleteAllMessages(): Boolean =
        try {
            resolver.delete(SmsUris.SMS, null, null)
            resolver.delete(SmsUris.MMS, null, null)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Deleting all messages is not allowed", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Message tables are unavailable", e)
            false
        }

    fun deleteMmsAttachments(): Boolean {
        val partIds = mutableListOf<Long>()
        querySafely(SmsUris.MMS_PART, arrayOf(SmsColumns.ID, PART_CT)) { cursor ->
            while (cursor.moveToNext()) {
                val contentType = cursor.getString(1).orEmpty()
                if (!contentType.startsWith("text/")) partIds += cursor.getLong(0)
            }
        }
        return try {
            partIds.forEach { id -> resolver.delete(ContentUris.withAppendedId(SmsUris.MMS_PART, id), null, null) }
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Deleting MMS attachments is not allowed", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "MMS parts table is unavailable", e)
            false
        }
    }

    private fun querySafely(
        uri: Uri,
        projection: Array<String>,
        selection: String? = null,
        args: Array<String>? = null,
        onCursor: (Cursor) -> Unit,
    ) {
        try {
            resolver.query(uri, projection, selection, args, null)?.use(onCursor)
        } catch (e: SecurityException) {
            Log.w(TAG, "Storage query is not allowed: $uri", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Storage query is unavailable: $uri", e)
        }
    }

    private companion object {
        const val TAG = "StorageDataSource"
        const val PART_MID = "mid"
        const val PART_CT = "ct"
        const val BUFFER_SIZE = 16 * 1024
    }
}
