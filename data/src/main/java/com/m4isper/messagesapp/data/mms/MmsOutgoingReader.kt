package com.m4isper.messagesapp.data.mms

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.Telephony
import android.util.Log
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.OutgoingMms
import com.m4isper.messagesapp.domain.model.VCard
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Читает упавшую исходящую MMS из её строки провайдера обратно в [OutgoingMms],
 * чтобы повторная отправка собрала новый M-Send.req без дубля в переписке.
 */
internal class MmsOutgoingReader(
    private val context: Context,
) {
    private val resolver get() = context.contentResolver

    fun read(
        mmsId: Long,
        fallbackAddress: String,
    ): OutgoingMms? {
        val subject = readSubject(mmsId)
        val addresses = readAddresses(mmsId).ifEmpty { listOf(fallbackAddress.trim()).filter { it.isNotEmpty() } }
        val parts = if (subject != null && addresses.isNotEmpty()) readParts(mmsId) else null
        return if (subject != null && parts != null) {
            OutgoingMms(
                addresses = addresses,
                body = parts.texts.joinToString(separator = "\n"),
                subject = subject,
                attachments = parts.attachments,
            )
        } else {
            null
        }
    }

    private fun readSubject(mmsId: Long): String? =
        query(ContentUris.withAppendedId(Telephony.Mms.CONTENT_URI, mmsId), arrayOf(SUBJECT)) { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0).orEmpty().trim() else null
        }

    private fun readAddresses(mmsId: Long): List<String> {
        val addresses = mutableListOf<Pair<Int, String>>()
        query(Uri.parse("content://mms/$mmsId/addr"), arrayOf(ADDRESS, TYPE)) { cursor ->
            while (cursor.moveToNext()) {
                val value = cursor.getString(0).orEmpty().trim()
                if (value.isNotEmpty()) addresses += cursor.getInt(1) to value
            }
        }
        val to = addresses.filter { (type, _) -> type == PduHeaders.TO }.map { (_, value) -> value }.distinct()
        return to.ifEmpty { addresses.map { (_, value) -> value }.distinct() }
    }

    private fun readParts(mmsId: Long): Parts? {
        val texts = mutableListOf<String>()
        val attachments = mutableListOf<MmsAttachmentDraft>()
        val outcome =
            runCatching {
                var failed = false
                resolver
                    .query(
                        CONTENT_URI,
                        arrayOf(ID, PART_CT, NAME, TEXT),
                        "${Telephony.Mms.Part.MSG_ID} = ?",
                        arrayOf(mmsId.toString()),
                        null,
                    )?.use { cursor ->
                        while (!failed && cursor.moveToNext()) {
                            failed = !appendPart(cursor, texts, attachments)
                        }
                    }
                if (failed) null else Parts(texts, attachments)
            }
        outcome.onFailure { error -> Log.w(TAG, "Unable to read MMS $mmsId parts", error) }
        return outcome.getOrNull()
    }

    private fun appendPart(
        cursor: Cursor,
        texts: MutableList<String>,
        attachments: MutableList<MmsAttachmentDraft>,
    ): Boolean {
        val id = cursor.getLong(0)
        val contentType =
            cursor
                .getString(1)
                .orEmpty()
                .trim()
                .lowercase()
        val name = cursor.getString(2).orEmpty().trim()
        val inlineText = if (cursor.isNull(3)) "" else cursor.getString(3).orEmpty()
        return when {
            contentType.isEmpty() || contentType == MMS_SMIL_TYPE -> true
            // Карточка контакта — вложение, хоть её тип и начинается с text/.
            VCard.looksLikeVCard(contentType, name) -> appendAttachment(id, contentType, name, attachments)
            contentType.startsWith("text/") -> {
                appendText(id, inlineText, texts)
                true
            }
            else -> appendAttachment(id, contentType, name, attachments)
        }
    }

    private fun appendText(
        partId: Long,
        inlineText: String,
        texts: MutableList<String>,
    ) {
        val text =
            inlineText.trim().ifEmpty {
                readBytes(partId)?.let { bytes -> decodeMmsText(0, bytes).trim() }.orEmpty()
            }
        if (text.isNotEmpty()) texts += text
    }

    private fun appendAttachment(
        partId: Long,
        contentType: String,
        name: String,
        attachments: MutableList<MmsAttachmentDraft>,
    ): Boolean {
        val data = readBytes(partId) ?: return false
        attachments += MmsAttachmentDraft(contentType = contentType, fileName = name, data = data)
        return true
    }

    private fun readBytes(partId: Long): ByteArray? =
        runCatching {
            resolver
                .openInputStream(ContentUris.withAppendedId(CONTENT_URI, partId))
                ?.use(::readBounded)
        }.getOrNull()

    private fun readBounded(input: InputStream): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0
        var read = input.read(buffer)
        while (read >= 0) {
            total += read
            if (total > MAX_PART_BYTES) return null
            output.write(buffer, 0, read)
            read = input.read(buffer)
        }
        return output.toByteArray().takeIf { it.isNotEmpty() }
    }

    private fun <T> query(
        uri: Uri,
        projection: Array<String>,
        block: (Cursor) -> T,
    ): T? =
        try {
            resolver.query(uri, projection, null, null, null)?.use(block)
        } catch (e: SecurityException) {
            logQueryError(uri, e)
            null
        } catch (e: IllegalArgumentException) {
            logQueryError(uri, e)
            null
        }

    private fun logQueryError(
        uri: Uri,
        error: Exception,
    ) {
        Log.w(TAG, "Unable to read $uri", error)
    }

    private data class Parts(
        val texts: List<String>,
        val attachments: List<MmsAttachmentDraft>,
    )

    private companion object {
        const val TAG = "MmsOutgoingReader"
        const val ID = "_id"
        const val PART_CT = "ct"
        const val SUBJECT = "sub"
        const val ADDRESS = "address"
        const val TYPE = "type"
        const val NAME = "name"
        const val TEXT = "text"
        const val BUFFER_SIZE = 8 * 1024
        const val MAX_PART_BYTES = 1024 * 1024
        val CONTENT_URI: Uri = Telephony.Mms.Part.CONTENT_URI
    }
}
