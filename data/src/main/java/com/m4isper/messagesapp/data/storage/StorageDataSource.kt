package com.m4isper.messagesapp.data.storage

import android.content.ContentResolver
import android.content.ContentUris
import android.database.Cursor
import android.net.Uri
import android.util.Log
import com.m4isper.messagesapp.data.sms.SmsColumns
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.PhotoCompressionResult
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
        val photoCount: Int,
        val photoBytes: Long,
        val countsByThread: Map<Long, Int>,
        val attachmentsByThread: Map<Long, ThreadAttachments>,
    )

    private data class ThreadAttachments(
        val count: Int,
        val bytes: Long,
        val photos: Int,
        val photoBytes: Long,
    )

    private data class AttachmentStats(
        val count: Int,
        val bytes: Long,
        val photos: Int,
        val photoBytes: Long,
    )

    fun loadUsage(): StorageUsage {
        val smsByThread = loadSmsCounts()
        val mms = loadMmsUsage()
        val threads =
            (smsByThread.keys + mms.countsByThread.keys).map { threadId ->
                val stats = mms.attachmentsByThread[threadId] ?: ThreadAttachments(0, 0L, 0, 0L)
                ThreadStorage(
                    threadId = threadId,
                    smsCount = smsByThread[threadId] ?: 0,
                    mmsCount = mms.countsByThread[threadId] ?: 0,
                    attachmentCount = stats.count,
                    attachmentBytes = stats.bytes,
                    photoCount = stats.photos,
                    photoBytes = stats.photoBytes,
                )
            }
        return StorageUsage(
            smsCount = smsByThread.values.sum(),
            mmsCount = mms.count,
            attachmentCount = mms.attachmentCount,
            attachmentBytes = mms.attachmentBytes,
            photoCount = mms.photoCount,
            photoBytes = mms.photoBytes,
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
        val mmsRows = loadMmsRows(counts)
        val attachments = mutableMapOf<Long, ThreadAttachments>()
        var attachmentCount = 0
        var attachmentBytes = 0L
        var photoCount = 0
        var photoBytes = 0L
        mmsRows.forEach { (mmsId, threadId) ->
            val stats = attachmentUsage(mmsId)
            if (stats.count > 0) {
                attachmentCount += stats.count
                attachmentBytes += stats.bytes
                photoCount += stats.photos
                photoBytes += stats.photoBytes
                val old = attachments[threadId] ?: ThreadAttachments(0, 0L, 0, 0L)
                attachments[threadId] =
                    ThreadAttachments(
                        count = old.count + stats.count,
                        bytes = old.bytes + stats.bytes,
                        photos = old.photos + stats.photos,
                        photoBytes = old.photoBytes + stats.photoBytes,
                    )
            }
        }
        return MmsUsage(
            count = counts.values.sum(),
            attachmentCount = attachmentCount,
            attachmentBytes = attachmentBytes,
            photoCount = photoCount,
            photoBytes = photoBytes,
            countsByThread = counts,
            attachmentsByThread = attachments,
        )
    }

    private fun loadMmsRows(counts: MutableMap<Long, Int>): List<Pair<Long, Long>> {
        val mmsRows = mutableListOf<Pair<Long, Long>>()
        querySafely(SmsUris.MMS, arrayOf(SmsColumns.ID, SmsColumns.THREAD_ID)) { cursor ->
            while (cursor.moveToNext()) {
                val mmsId = cursor.getLong(0)
                val threadId = cursor.getLong(1)
                counts[threadId] = (counts[threadId] ?: 0) + 1
                if (mmsId > 0L) mmsRows += mmsId to threadId
            }
        }
        return mmsRows
    }

    private fun attachmentUsage(mmsId: Long): AttachmentStats {
        var count = 0
        var bytes = 0L
        var photos = 0
        var photoBytes = 0L
        querySafely(
            SmsUris.MMS_PART,
            arrayOf(SmsColumns.ID, PART_CT),
            selection = "$PART_MID = ?",
            args = arrayOf(mmsId.toString()),
        ) { cursor ->
            while (cursor.moveToNext()) {
                val contentType = cursor.getString(1).orEmpty()
                if (contentType.startsWith("text/")) continue
                val size = partBytes(cursor.getLong(0)).size.toLong()
                count++
                bytes += size
                if (contentType.startsWith("image/")) {
                    photos++
                    photoBytes += size
                }
            }
        }
        return AttachmentStats(count = count, bytes = bytes, photos = photos, photoBytes = photoBytes)
    }

    private fun partBytes(partId: Long): ByteArray {
        val uri = ContentUris.withAppendedId(SmsUris.MMS_PART, partId)
        return runCatching { resolver.openInputStream(uri)?.use(::readStream) ?: ByteArray(0) }
            .getOrDefault(ByteArray(0))
    }

    /** Пережимает фото-части MMS в JPEG и возвращает итог; логика вынесена в MmsPhotoCompressor. */
    fun compressMmsPhotos(quality: MmsQuality): PhotoCompressionResult = MmsPhotoCompressor(resolver).compress(quality)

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
    }

    private fun readStream(stream: InputStream): ByteArray = stream.readBytes()
}
