package com.m4isper.messagesapp.data.mms

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.provider.Telephony
import android.util.Base64
import android.util.Log
import com.m4isper.messagesapp.data.mmslib.ContentType
import com.m4isper.messagesapp.data.mmslib.pdu.CharacterSets
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.data.sms.SmsColumns
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.data.sms.mergeSubjectAndText
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.MmsPartData
import com.m4isper.messagesapp.domain.model.VCard
import com.m4isper.messagesapp.domain.util.ignoreFailure

/**
 * Восстанавливает MMS из локального JSON-бэкапа: строка `mms` в нужной папке
 * (входящие или исходящие), адрес, текстовая часть и вложения из base64.
 * Ключ дедупликации — время (в секундах), направление и текст: повторный
 * импорт того же файла не создаёт дублей.
 */
internal class MmsBackupImporter(
    private val context: Context,
) {
    private val resolver = context.contentResolver
    private val writer = MmsProviderWriter(context)

    fun fingerprint(message: BackupMessage): String =
        mmsFingerprint(message.timestampMillis / MILLIS_PER_SECOND, message.outgoing, message.body)

    /** Ключи уже сохранённых MMS; при недоступном провайдере — пустое множество. */
    fun existingFingerprints(): Set<String> {
        val keys = mutableSetOf<String>()
        try {
            val texts = textPartsByMessage()
            resolver
                .query(
                    SmsUris.MMS,
                    arrayOf(SmsColumns.ID, SmsColumns.DATE, SmsColumns.MMS_MESSAGE_BOX, SmsColumns.MMS_SUBJECT),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val text = texts[cursor.getLong(0)].orEmpty().joinToString(separator = "\n")
                        val body = mergeSubjectAndText(cursor.getString(3).orEmpty(), text)
                        keys +=
                            mmsFingerprint(
                                dateSeconds = cursor.getLong(1),
                                outgoing = cursor.getInt(2) != SmsColumns.MMS_BOX_INBOX,
                                body = body,
                            )
                    }
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "Reading MMS for import dedupe is not allowed", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "MMS table is unavailable for import dedupe", e)
        }
        return keys
    }

    /** Вставляет MMS с адресом, текстом и вложениями; при сбое удаляет начатую строку. */
    fun insert(message: BackupMessage): Boolean {
        val parts = partsOf(message)
        val mmsId = insertEmptyRow(message, parts)
        return if (mmsId == null) {
            false
        } else {
            val outcome = writeParts(mmsId, message, parts)
            if (outcome.isFailure) {
                Log.w(TAG, "Importing MMS $mmsId failed", outcome.exceptionOrNull())
                ignoreFailure { writer.deleteMessage(mmsId) }
            }
            outcome.isSuccess
        }
    }

    private fun insertEmptyRow(
        message: BackupMessage,
        parts: List<MmsPartData>,
    ): Long? {
        val threadId =
            runCatching { Telephony.Threads.getOrCreateThreadId(context, setOf(message.address)) }
                .getOrNull()
                ?: return null
        return runCatching { writer.insertMainRow(mainRowValues(message, threadId, parts)) }.getOrNull()
    }

    private fun writeParts(
        mmsId: Long,
        message: BackupMessage,
        parts: List<MmsPartData>,
    ): Result<Unit> =
        runCatching {
            val addressType = if (message.outgoing) PduHeaders.TO else PduHeaders.FROM
            writer.insertAddress(mmsId, message.address, addressType)
            parts.forEach { part -> writer.insertPart(mmsId, part) }
        }

    private fun mainRowValues(
        message: BackupMessage,
        threadId: Long,
        parts: List<MmsPartData>,
    ): ContentValues =
        ContentValues().apply {
            put(
                Telephony.Mms.MESSAGE_BOX,
                if (message.outgoing) Telephony.Mms.MESSAGE_BOX_SENT else Telephony.Mms.MESSAGE_BOX_INBOX,
            )
            put(Telephony.Mms.THREAD_ID, threadId)
            put(Telephony.Mms.DATE, message.timestampMillis / MILLIS_PER_SECOND)
            put(Telephony.Mms.READ, if (message.read) 1 else 0)
            put(Telephony.Mms.SEEN, if (message.read) 1 else 0)
            put(Telephony.Mms.SUBJECT, "")
            put(Telephony.Mms.SUBJECT_CHARSET, CharacterSets.UTF_8)
            put(Telephony.Mms.CONTENT_TYPE, ContentType.MMS_MULTIPART_RELATED)
            put(
                Telephony.Mms.MESSAGE_TYPE,
                if (message.outgoing) PduHeaders.MESSAGE_TYPE_SEND_REQ else PduHeaders.MESSAGE_TYPE_RETRIEVE_CONF,
            )
            put(Telephony.Mms.MESSAGE_SIZE, mmsPayloadSize(parts).toInt())
            put(Telephony.Mms.TEXT_ONLY, if (isMmsTextOnly(parts)) 1 else 0)
            put(Telephony.Mms.CREATOR, context.packageName)
        }

    /** Текстовая часть (если есть текст) и вложения с декодированным base64. */
    private fun partsOf(message: BackupMessage): List<MmsPartData> {
        val parts = mutableListOf<MmsPartData>()
        if (message.body.isNotBlank()) {
            parts += MmsPartData(contentType = MMS_TEXT_PLAIN, text = message.body)
        }
        message.attachments.forEach { attachment -> attachmentPart(attachment)?.let(parts::add) }
        return parts
    }

    private fun attachmentPart(attachment: BackupAttachment): MmsPartData? {
        val data =
            attachment.dataBase64?.let { encoded ->
                runCatching { Base64.decode(encoded, Base64.DEFAULT) }.getOrNull()
            }
        return if (data != null && data.isNotEmpty() && attachment.contentType.isNotBlank()) {
            MmsPartData(contentType = attachment.contentType, fileName = attachment.fileName, data = data)
        } else {
            null
        }
    }

    private fun textPartsByMessage(): Map<Long, List<String>> {
        val parts = mutableMapOf<Long, MutableList<String>>()
        resolver
            .query(SmsUris.MMS_PART, arrayOf(PART_MID, PART_TEXT, PART_CT), "$PART_CT LIKE 'text/%'", null, null)
            ?.use { cursor ->
                while (cursor.moveToNext()) collectTextPart(cursor, parts)
            }
        return parts
    }

    private fun collectTextPart(
        cursor: Cursor,
        parts: MutableMap<Long, MutableList<String>>,
    ) {
        // vCard — вложение, в текст тела (и отпечаток) не входит — как и при экспорте.
        if (VCard.looksLikeVCard(cursor.textAt(PART_CT))) return
        val text = cursor.textAt(PART_TEXT).trim()
        if (text.isNotEmpty()) parts.getOrPut(cursor.getLong(0)) { mutableListOf() }.add(text)
    }

    /** Колонка курсора или пустая строка, если провайдер её не вернул. */
    private fun Cursor.textAt(column: String): String {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getString(index).orEmpty() else ""
    }

    private companion object {
        const val TAG = "MmsBackupImporter"
        const val MILLIS_PER_SECOND = 1000L
        const val PART_MID = "mid"
        const val PART_TEXT = "text"
        const val PART_CT = "ct"
    }
}

/** Ключ MMS для дедупликации импорта: время в секундах, направление и текст. */
internal fun mmsFingerprint(
    dateSeconds: Long,
    outgoing: Boolean,
    body: String,
): String = listOf("mms", dateSeconds.toString(), outgoing.toString(), body).joinToString("\u0000")
