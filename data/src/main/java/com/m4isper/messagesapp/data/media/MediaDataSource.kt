package com.m4isper.messagesapp.data.media

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.util.Log
import com.m4isper.messagesapp.data.sms.SmsColumns
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.domain.model.MediaItem

/** Читает все нетекстовые части MMS вместе с веткой и датой сообщения. */
internal class MediaDataSource(
    private val resolver: ContentResolver,
) {
    fun loadMedia(): List<MediaItem> {
        val mmsById = loadMmsInfo()
        val items = mutableListOf<MediaItem>()
        if (mmsById.isNotEmpty()) {
            querySafely(SmsUris.MMS_PART, arrayOf(PART_ID, PART_MID, PART_CT, PART_NAME)) { cursor ->
                collectParts(cursor, mmsById, items)
            }
        }
        return items.sortedWith(compareByDescending<MediaItem> { it.dateMillis }.thenByDescending { it.partId })
    }

    private fun collectParts(
        cursor: Cursor,
        mmsById: Map<Long, MmsInfo>,
        items: MutableList<MediaItem>,
    ) {
        while (cursor.moveToNext()) {
            val partId = cursor.getLong(0)
            val mmsId = cursor.getLong(1)
            val contentType =
                cursor
                    .getString(2)
                    .orEmpty()
                    .trim()
                    .lowercase()
            val info = mmsById[mmsId]
            if (partId <= 0 || info == null || !isAttachmentType(contentType)) continue
            val name = cursor.getString(3).orEmpty().trim()
            items +=
                MediaItem(
                    partId = partId,
                    mmsId = mmsId,
                    threadId = info.threadId,
                    contentType = contentType,
                    fileName = name,
                    dateMillis = info.dateMillis,
                )
        }
    }

    private fun loadMmsInfo(): Map<Long, MmsInfo> {
        val result = mutableMapOf<Long, MmsInfo>()
        querySafely(SmsUris.MMS, arrayOf(SmsColumns.ID, SmsColumns.THREAD_ID, SmsColumns.DATE)) { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                val threadId = cursor.getLong(1)
                // Провайдер MMS хранит дату в секундах.
                val dateMillis = cursor.getLong(2) * MILLIS_PER_SECOND
                if (id > 0) result[id] = MmsInfo(threadId = threadId, dateMillis = dateMillis)
            }
        }
        return result
    }

    private fun querySafely(
        uri: Uri,
        projection: Array<String>,
        onCursor: (Cursor) -> Unit,
    ) {
        try {
            resolver.query(uri, projection, null, null, null)?.use(onCursor)
        } catch (e: SecurityException) {
            Log.w(TAG, "Media query is not allowed: $uri", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Media query is unavailable: $uri", e)
        }
    }

    private data class MmsInfo(
        val threadId: Long,
        val dateMillis: Long,
    )

    private companion object {
        const val TAG = "MediaDataSource"
        const val PART_ID = "_id"
        const val PART_MID = "mid"
        const val PART_CT = "ct"
        const val PART_NAME = "name"
        const val MILLIS_PER_SECOND = 1000L
        const val SMIL_TYPE = "application/smil"

        fun isAttachmentType(contentType: String): Boolean =
            contentType.isNotEmpty() && !contentType.startsWith("text/") && contentType != SMIL_TYPE
    }
}
