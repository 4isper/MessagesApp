package com.m4isper.messagesapp.data.mms

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import com.m4isper.messagesapp.data.mmslib.pdu.CharacterSets
import com.m4isper.messagesapp.domain.model.MmsPartData

/**
 * Низкоуровневая запись строк MMS в системный Telephony-провайдер: основная
 * строка `mms`, адреса `mms/<id>/addr` и части `mms/<id>/part` (текст inline,
 * бинарные данные — через openOutputStream). Общая для входящих и исходящих.
 */
internal class MmsProviderWriter(
    context: Context,
) {
    private val resolver = context.contentResolver

    fun insertMainRow(values: ContentValues): Long? {
        val uri = resolver.insert(Telephony.Mms.CONTENT_URI, values) ?: return null
        return ContentUris.parseId(uri)
    }

    fun insertAddress(
        mmsId: Long,
        address: String,
        type: Int,
    ) {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return
        val values =
            ContentValues().apply {
                put(Telephony.Mms.Addr.ADDRESS, trimmed)
                put(Telephony.Mms.Addr.TYPE, type)
                put(Telephony.Mms.Addr.CHARSET, CharacterSets.UTF_8)
            }
        if (resolver.insert(addressUri(mmsId), values) == null) {
            throw IllegalStateException("MMS address insert failed")
        }
    }

    fun insertPart(
        mmsId: Long,
        part: MmsPartData,
    ) {
        val contentType = normalizeMmsContentType(part.contentType)
        val values =
            ContentValues().apply {
                put(Telephony.Mms.Part.CONTENT_TYPE, contentType)
                if (part.fileName.isNotBlank()) put(Telephony.Mms.Part.NAME, part.fileName)
                if (part.contentLocation.isNotBlank()) {
                    put(Telephony.Mms.Part.CONTENT_LOCATION, part.contentLocation)
                }
                if (part.contentId.isNotBlank()) put(Telephony.Mms.Part.CONTENT_ID, part.contentId)
                if (part.text != null) put(Telephony.Mms.Part.TEXT, part.text)
                if (contentType == MMS_SMIL_TYPE) put(Telephony.Mms.Part.SEQ, -1)
            }
        val partUri =
            resolver.insert(partUri(mmsId), values)
                ?: throw IllegalStateException("MMS part insert failed: $contentType")
        val data = part.data ?: return
        val stream =
            resolver.openOutputStream(partUri)
                ?: throw IllegalStateException("MMS part stream failed: $contentType")
        stream.use { output -> output.write(data) }
    }

    fun updateMessage(
        mmsId: Long,
        values: ContentValues,
    ): Int =
        try {
            resolver.update(messageUri(mmsId), values, null, null)
        } catch (e: SecurityException) {
            logUpdateDenied(mmsId, e)
            0
        } catch (e: IllegalArgumentException) {
            logUpdateDenied(mmsId, e)
            0
        }

    fun deleteMessage(mmsId: Long): Int = runCatching { resolver.delete(messageUri(mmsId), null, null) }.getOrDefault(0)

    fun readBox(mmsId: Long): Int? =
        try {
            resolver
                .query(messageUri(mmsId), arrayOf(BOX_COLUMN), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else null }
        } catch (e: SecurityException) {
            logUpdateDenied(mmsId, e)
            null
        } catch (e: IllegalArgumentException) {
            logUpdateDenied(mmsId, e)
            null
        }

    private fun messageUri(mmsId: Long): Uri = ContentUris.withAppendedId(Telephony.Mms.CONTENT_URI, mmsId)

    private fun addressUri(mmsId: Long): Uri = Uri.parse("content://mms/$mmsId/addr")

    private fun partUri(mmsId: Long): Uri = Uri.parse("content://mms/$mmsId/part")

    private fun logUpdateDenied(
        mmsId: Long,
        error: Exception,
    ) {
        android.util.Log.w(TAG, "MMS row $mmsId is unavailable", error)
    }

    private companion object {
        const val TAG = "MmsProviderWriter"
        const val BOX_COLUMN = "msg_box"
    }
}
