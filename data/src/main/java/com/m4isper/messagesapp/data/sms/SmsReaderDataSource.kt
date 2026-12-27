package com.m4isper.messagesapp.data.sms

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.util.Log
import com.m4isper.messagesapp.data.mms.decodeMmsText
import com.m4isper.messagesapp.domain.mms.SmilPart
import com.m4isper.messagesapp.domain.mms.parseSmilSlides
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MmsAttachment
import com.m4isper.messagesapp.domain.model.MmsSlide
import com.m4isper.messagesapp.domain.model.VCard
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Сырая строка диалога из `content://mms-sms/conversations?simple=true`. */
data class RawConversation(
    val threadId: Long,
    val dateMillis: Long,
    val messageCount: Int,
    val snippet: String,
    val recipientIds: List<Long>,
)

/**
 * Чтение SMS/MMS через системный провайдер. Все методы блокирующие:
 * вызывающий сам отвечает за Dispatchers.IO.
 */
@Inject
@SingleIn(AppScope::class)
@Suppress("TooManyFunctions", "LargeClass") // Чтение SMS/MMS: ветки, сообщения, непрочитанные и короткая история.
class SmsReaderDataSource(
    private val context: Context,
) {
    private val resolver: ContentResolver
        get() = context.contentResolver

    fun loadConversationRows(): List<RawConversation> {
        val uri =
            SmsUris.CONVERSATIONS
                .buildUpon()
                .appendQueryParameter("simple", "true")
                .build()
        val projection =
            arrayOf(
                SmsColumns.ID,
                SmsColumns.DATE,
                SmsColumns.MESSAGE_COUNT,
                SmsColumns.SNIPPET,
                SmsColumns.RECIPIENT_IDS,
            )
        val rows = mutableListOf<RawConversation>()
        try {
            resolver.query(uri, projection, null, null, "${SmsColumns.DATE} DESC")?.use { cursor ->
                while (cursor.moveToNext()) {
                    rows +=
                        RawConversation(
                            threadId = cursor.longOf(SmsColumns.ID),
                            dateMillis = cursor.longOrZero(SmsColumns.DATE),
                            messageCount = cursor.intOrZero(SmsColumns.MESSAGE_COUNT),
                            snippet = cursor.stringOrNull(SmsColumns.SNIPPET).orEmpty(),
                            recipientIds = parseRecipientIds(cursor.stringOrNull(SmsColumns.RECIPIENT_IDS)),
                        )
                }
            }
        } catch (e: SecurityException) {
            // Нет READ_SMS (первый запуск до выдачи разрешения): список пуст, а не падаем.
            Log.w(TAG, "Conversations are unavailable", e)
        }
        return rows
    }

    /** id канонических адресов → номера; возвращаются только запрошенные id. */
    fun loadCanonicalAddresses(ids: Set<Long>): Map<Long, String> {
        if (ids.isEmpty()) return emptyMap()
        val result = mutableMapOf<Long, String>()
        val projection = arrayOf(SmsColumns.CANONICAL_ID, SmsColumns.CANONICAL_ADDRESS)
        val cursor =
            try {
                resolver.query(SmsUris.CANONICAL_ADDRESSES, projection, null, null, null)
            } catch (e: SecurityException) {
                Log.w(TAG, "Canonical addresses are unavailable", e)
                null
            }
        cursor?.use { rows ->
            while (rows.moveToNext()) {
                val id = rows.longOf(SmsColumns.CANONICAL_ID)
                if (id in ids) {
                    result[id] = rows.stringOrNull(SmsColumns.CANONICAL_ADDRESS).orEmpty()
                }
            }
        }
        return result
    }

    /** Число непрочитанных по веткам: SMS и MMS считаются вместе, с учётом локальных отметок. */
    fun loadUnreadCounts(localRead: LocalReadState = LocalReadState()): Map<Long, Int> {
        val counts = mutableMapOf<Long, Int>()
        val providerUnread = mutableSetOf<String>()
        countUnread(SmsUris.SMS, SMS_MESSAGE_PREFIX, localRead, counts, providerUnread)
        countUnread(SmsUris.MMS, MMS_MESSAGE_PREFIX, localRead, counts, providerUnread)
        // Сообщения, прочитанные в провайдере, но отмеченные непрочитанными локально.
        localRead.unreadThreads.forEach { (key, threadId) ->
            if (key !in providerUnread) counts[threadId] = (counts[threadId] ?: 0) + 1
        }
        return counts
    }

    fun loadMessages(
        threadId: Long,
        localRead: LocalReadState = LocalReadState(),
    ): List<Message> {
        val messages = loadSmsMessages(threadId) + loadMmsMessages(threadId)
        return messages
            .sortedWith(compareBy<Message> { it.timestampMillis }.thenBy { it.stableKey })
            .map { message -> message.withLocalRead(localRead) }
    }

    /** Последние [limit] сообщений ветки по возрастанию времени: без чтения всей истории. */
    fun loadRecentMessages(
        threadId: Long,
        limit: Int,
        localRead: LocalReadState = LocalReadState(),
    ): List<Message> {
        if (limit <= 0) return emptyList()
        val messages =
            recentMessagesOf(SmsUris.SMS, threadId, limit, SMS_PROJECTION) { smsMessageOf(it) } +
                recentMessagesOf(SmsUris.MMS, threadId, limit, MMS_PROJECTION) { mmsMessageOf(it) }
        return messages
            .sortedWith(compareBy<Message> { it.timestampMillis }.thenBy { it.stableKey })
            .takeLast(limit)
            .map { message -> message.withLocalRead(localRead) }
    }

    private fun recentMessagesOf(
        table: Uri,
        threadId: Long,
        limit: Int,
        projection: Array<String>,
        mapRow: (Cursor) -> Message?,
    ): List<Message> {
        val result = mutableListOf<Message>()
        val cursor =
            try {
                resolver.query(
                    table,
                    projection,
                    "${SmsColumns.THREAD_ID} = ?",
                    arrayOf(threadId.toString()),
                    "${SmsColumns.DATE} DESC",
                )
            } catch (e: SecurityException) {
                Log.w(TAG, "Recent messages are unavailable for $table", e)
                null
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Recent messages table is unavailable on this device", e)
                null
            }
        cursor?.use { rows ->
            while (result.size < limit && rows.moveToNext()) {
                val message = mapRow(rows) ?: continue
                result += message
            }
        }
        return result
    }

    /** Прочитанность сообщений ветки в провайдере: ключ сообщения → флаг `read`. */
    fun loadMessageReadStates(threadId: Long): Map<String, Boolean> {
        val states = mutableMapOf<String, Boolean>()
        val args = arrayOf(threadId.toString())
        readStatesOf(SmsUris.SMS, SMS_MESSAGE_PREFIX, args, states)
        readStatesOf(SmsUris.MMS, MMS_MESSAGE_PREFIX, args, states)
        return states
    }

    /** Ключ последнего сообщения ветки: SMS приоритетнее MMS, как в отметке «непрочитано». */
    fun latestMessageKey(threadId: Long): String? {
        val args = arrayOf(threadId.toString())
        return latestKeyOf(SmsUris.SMS, SMS_MESSAGE_PREFIX, args) ?: latestKeyOf(SmsUris.MMS, MMS_MESSAGE_PREFIX, args)
    }

    private fun countUnread(
        table: Uri,
        prefix: String,
        localRead: LocalReadState,
        into: MutableMap<Long, Int>,
        providerUnread: MutableSet<String>,
    ) {
        val projection = arrayOf(SmsColumns.ID, SmsColumns.THREAD_ID)
        val cursor =
            try {
                resolver.query(table, projection, "${SmsColumns.READ} = 0", null, null)
            } catch (e: SecurityException) {
                Log.w(TAG, "Unread count is unavailable for $table", e)
                null
            }
        cursor?.use { rows ->
            while (rows.moveToNext()) {
                val key = "$prefix${rows.longOf(SmsColumns.ID)}"
                providerUnread += key
                if (key in localRead.readThreads) continue
                val threadId = rows.longOrZero(SmsColumns.THREAD_ID)
                into[threadId] = (into[threadId] ?: 0) + 1
            }
        }
    }

    private fun readStatesOf(
        table: Uri,
        prefix: String,
        args: Array<String>,
        into: MutableMap<String, Boolean>,
    ) {
        try {
            resolver
                .query(
                    table,
                    arrayOf(SmsColumns.ID, SmsColumns.READ),
                    "${SmsColumns.THREAD_ID} = ?",
                    args,
                    null,
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        into["$prefix${cursor.longOf(SmsColumns.ID)}"] = cursor.intOrZero(SmsColumns.READ) != 0
                    }
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "Read states are unavailable for $table", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Read states table is unavailable on this device", e)
        }
    }

    private fun latestKeyOf(
        table: Uri,
        prefix: String,
        args: Array<String>,
    ): String? =
        try {
            resolver
                .query(table, arrayOf(SmsColumns.ID), "${SmsColumns.THREAD_ID} = ?", args, "${SmsColumns.DATE} DESC")
                ?.use { cursor -> if (cursor.moveToFirst()) "$prefix${cursor.longOf(SmsColumns.ID)}" else null }
        } catch (e: SecurityException) {
            Log.w(TAG, "Latest message is unavailable for $table", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Latest message table is unavailable on this device", e)
            null
        }

    private fun Message.withLocalRead(localRead: LocalReadState): Message {
        val read = localRead.effectiveRead(stableKey, isRead)
        return if (read == isRead) this else copy(isRead = read)
    }

    private fun loadSmsMessages(threadId: Long): List<Message> {
        val projection =
            arrayOf(
                SmsColumns.ID,
                SmsColumns.THREAD_ID,
                SmsColumns.ADDRESS,
                SmsColumns.BODY,
                SmsColumns.DATE,
                SmsColumns.TYPE,
                SmsColumns.READ,
                SmsColumns.STATUS,
                SmsColumns.SUB_ID,
            )
        val messages = mutableListOf<Message>()
        resolver
            .query(
                SmsUris.SMS,
                projection,
                "${SmsColumns.THREAD_ID} = ?",
                arrayOf(threadId.toString()),
                "${SmsColumns.DATE} ASC, ${SmsColumns.ID} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    smsMessageOf(cursor)?.let(messages::add)
                }
            }
        return messages
    }

    private fun smsMessageOf(cursor: Cursor): Message? {
        val type = cursor.intOrZero(SmsColumns.TYPE)
        val status = cursor.intOrZero(SmsColumns.STATUS, SmsColumns.STATUS_NONE)
        val mapped = smsState(type, status) ?: return null
        return Message(
            id = cursor.longOf(SmsColumns.ID),
            threadId = cursor.longOrZero(SmsColumns.THREAD_ID),
            address = cursor.stringOrNull(SmsColumns.ADDRESS).orEmpty(),
            body = cursor.stringOrNull(SmsColumns.BODY).orEmpty(),
            timestampMillis = cursor.longOrZero(SmsColumns.DATE),
            direction = mapped.first,
            status = mapped.second,
            isRead = cursor.intOrZero(SmsColumns.READ) != 0,
            isMms = false,
            subscriptionId = cursor.intOrNull(SmsColumns.SUB_ID)?.takeIf { it >= 0 },
        )
    }

    private fun loadMmsMessages(threadId: Long): List<Message> {
        val projection =
            arrayOf(
                SmsColumns.ID,
                SmsColumns.THREAD_ID,
                SmsColumns.DATE,
                SmsColumns.MMS_MESSAGE_BOX,
                SmsColumns.READ,
                SmsColumns.MMS_SUBJECT,
            )
        val messages = mutableListOf<Message>()
        try {
            resolver
                .query(
                    SmsUris.MMS,
                    projection,
                    "${SmsColumns.THREAD_ID} = ?",
                    arrayOf(threadId.toString()),
                    "${SmsColumns.DATE} ASC",
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        mmsMessageOf(cursor)?.let(messages::add)
                    }
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "MMS messages are unavailable for thread $threadId", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "MMS table is unavailable on this device", e)
        }
        return messages
    }

    private fun mmsMessageOf(cursor: Cursor): Message? {
        val mapped = mmsState(cursor.intOrZero(SmsColumns.MMS_MESSAGE_BOX)) ?: return null
        val id = cursor.longOf(SmsColumns.ID)
        val subject = cursor.stringOrNull(SmsColumns.MMS_SUBJECT).orEmpty().trim()
        val parts = loadMmsParts(id)
        val body = listOf(subject, parts.text).filter { it.isNotEmpty() }.joinToString(separator = "\n")
        val box = cursor.intOrZero(SmsColumns.MMS_MESSAGE_BOX)
        return Message(
            id = id,
            threadId = cursor.longOrZero(SmsColumns.THREAD_ID),
            address = readMmsAddress(resolver, id, box),
            body = body,
            // Провайдер MMS хранит дату в секундах, SMS — в миллисекундах.
            timestampMillis = cursor.longOrZero(SmsColumns.DATE) * MILLIS_PER_SECOND,
            direction = mapped.first,
            status = mapped.second,
            isRead = cursor.intOrZero(SmsColumns.READ) != 0,
            isMms = true,
            attachments = parts.attachments,
            slides = parts.slides,
        )
    }

    /** Текстовые части MMS идут в тело сообщения, остальные (кроме SMIL) — вложения; SMIL даёт слайды. */
    private fun loadMmsParts(mmsId: Long): MmsParts {
        val builder = MmsPartsBuilder()
        val collector = MmsPartsCollector(resolver)
        try {
            resolver
                .query(
                    SmsUris.MMS_PART,
                    arrayOf(PART_ID, PART_MID, PART_CT, PART_TEXT, PART_NAME, PART_CHARSET, PART_CID, PART_CL, PART_FN),
                    "$PART_MID = ?",
                    arrayOf(mmsId.toString()),
                    null,
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        collector.collect(cursor, builder)
                    }
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "MMS parts are unavailable for message $mmsId", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "MMS part table is unavailable on this device", e)
        }
        val slides =
            builder.smilXml?.let { smil -> parseSmilSlides(smil, builder.smilParts) }.orEmpty()
        return MmsParts(builder.texts.joinToString(separator = "\n"), builder.attachments, slides)
    }

    private class MmsPartsCollector(
        private val resolver: ContentResolver,
    ) {
        fun collect(
            cursor: Cursor,
            builder: MmsPartsBuilder,
        ) {
            val meta = metaOf(cursor)
            when {
                meta.contentType == SMIL_TYPE -> attachSmil(meta, builder)
                isVCard(meta) && meta.partId > 0 -> attachVCard(meta, builder)
                meta.contentType.startsWith("text/") -> attachText(meta, builder)
                meta.contentType.isNotEmpty() && meta.partId > 0 -> attachMedia(meta, builder)
            }
        }

        /** vCard-часть: карточка контакта — вложение, а не текст сообщения. */
        private fun isVCard(meta: MmsPartMeta): Boolean =
            VCard.looksLikeVCard(meta.contentType, meta.name.ifEmpty { meta.fileName })

        /** Карточка контакта не идёт ни в тело сообщения, ни в слайды: её открывают из чипа. */
        private fun attachVCard(
            meta: MmsPartMeta,
            builder: MmsPartsBuilder,
        ) {
            builder.attachments +=
                MmsAttachment(
                    partId = meta.partId,
                    contentType = meta.contentType.ifEmpty { VCard.MIME_TYPE },
                    fileName = meta.name.ifEmpty { meta.fileName },
                )
        }

        private fun metaOf(cursor: Cursor): MmsPartMeta {
            val name = cursor.stringOrNull(PART_NAME).orEmpty().trim()
            return MmsPartMeta(
                partId = cursor.longOrZero(PART_ID),
                contentType =
                    cursor
                        .stringOrNull(PART_CT)
                        .orEmpty()
                        .trim()
                        .lowercase(),
                inlineText = cursor.stringOrNull(PART_TEXT).orEmpty().trim(),
                charset = cursor.intOrZero(PART_CHARSET),
                name = name,
                fileName =
                    cursor
                        .stringOrNull(PART_FN)
                        .orEmpty()
                        .trim()
                        .ifEmpty { name },
                contentId = cursor.stringOrNull(PART_CID).orEmpty().trim(),
                contentLocation = cursor.stringOrNull(PART_CL).orEmpty().trim(),
            )
        }

        private fun attachSmil(
            meta: MmsPartMeta,
            builder: MmsPartsBuilder,
        ) {
            if (meta.partId > 0) builder.smilXml = textOf(meta)
        }

        private fun attachText(
            meta: MmsPartMeta,
            builder: MmsPartsBuilder,
        ) {
            val text = textOf(meta)
            if (text.isNotEmpty()) builder.texts += text
            if (meta.partId > 0) builder.smilParts += smilPartOf(meta, text)
        }

        private fun attachMedia(
            meta: MmsPartMeta,
            builder: MmsPartsBuilder,
        ) {
            builder.attachments +=
                MmsAttachment(partId = meta.partId, contentType = meta.contentType, fileName = meta.name)
            builder.smilParts += smilPartOf(meta, text = "")
        }

        private fun textOf(meta: MmsPartMeta): String {
            val inline = meta.inlineText
            return if (inline.isNotEmpty() || meta.partId <= 0) {
                inline
            } else {
                readMmsPartText(resolver, meta.partId, meta.charset)
            }
        }

        private fun smilPartOf(
            meta: MmsPartMeta,
            text: String,
        ): SmilPart =
            SmilPart(
                partId = meta.partId,
                contentType = meta.contentType,
                contentId = meta.contentId,
                contentLocation = meta.contentLocation,
                fileName = meta.fileName,
                text = text,
            )
    }

    private data class MmsPartMeta(
        val partId: Long,
        val contentType: String,
        val inlineText: String,
        val charset: Int,
        val name: String,
        val fileName: String,
        val contentId: String,
        val contentLocation: String,
    )

    private class MmsPartsBuilder {
        val texts = mutableListOf<String>()
        val attachments = mutableListOf<MmsAttachment>()
        val smilParts = mutableListOf<SmilPart>()
        var smilXml: String? = null
    }

    private data class MmsParts(
        val text: String,
        val attachments: List<MmsAttachment>,
        val slides: List<MmsSlide>,
    )

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val TAG = "SmsReaderDataSource"
        const val PART_ID = "_id"
        const val PART_MID = "mid"
        const val PART_CT = "ct"
        const val PART_TEXT = "text"
        const val PART_NAME = "name"
        const val PART_CHARSET = "chset"
        const val PART_CID = "cid"
        const val PART_CL = "cl"
        const val PART_FN = "fn"
        const val SMIL_TYPE = "application/smil"

        val SMS_PROJECTION =
            arrayOf(
                SmsColumns.ID,
                SmsColumns.THREAD_ID,
                SmsColumns.ADDRESS,
                SmsColumns.BODY,
                SmsColumns.DATE,
                SmsColumns.TYPE,
                SmsColumns.READ,
                SmsColumns.STATUS,
                SmsColumns.SUB_ID,
            )
        val MMS_PROJECTION =
            arrayOf(
                SmsColumns.ID,
                SmsColumns.THREAD_ID,
                SmsColumns.DATE,
                SmsColumns.MMS_MESSAGE_BOX,
                SmsColumns.READ,
                SmsColumns.MMS_SUBJECT,
            )
    }
}

/** Системный PduPersister может хранить текст части файлом, а не в колонке text. */
private fun readMmsPartText(
    resolver: ContentResolver,
    partId: Long,
    charset: Int,
): String {
    if (partId <= 0) return ""
    val outcome =
        runCatching {
            resolver
                .openInputStream(Uri.parse("$MMS_PART_URI_PREFIX/$partId"))
                ?.use { input ->
                    val bytes = input.readAtMost(MAX_TEXT_PART_BYTES) ?: return@use ""
                    decodeMmsText(charset, bytes).trim()
                }.orEmpty()
        }
    outcome.onFailure { error -> Log.w(READER_TAG, "MMS text part $partId is unreadable", error) }
    return outcome.getOrDefault("")
}

private fun InputStream.readAtMost(limit: Int): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(READ_BUFFER)
    var total = 0
    var read = read(buffer)
    while (read >= 0) {
        total += read
        if (total > limit) return null
        output.write(buffer, 0, read)
        read = read(buffer)
    }
    return output.toByteArray()
}

private const val READ_BUFFER = 8 * 1024
private const val READER_TAG = "SmsReaderDataSource"
private const val MMS_PART_URI_PREFIX = "content://mms/part"
private const val MAX_TEXT_PART_BYTES = 64 * 1024

private fun parseRecipientIds(raw: String?): List<Long> = raw?.split(' ')?.mapNotNull { it.toLongOrNull() }.orEmpty()

private fun smsState(
    type: Int,
    status: Int,
): Pair<MessageDirection, MessageStatus>? =
    when (type) {
        SmsColumns.TYPE_INBOX -> MessageDirection.INCOMING to MessageStatus.RECEIVED
        SmsColumns.TYPE_SENT ->
            MessageDirection.OUTGOING to
                if (status == SmsColumns.STATUS_FAILED) MessageStatus.FAILED else MessageStatus.SENT
        SmsColumns.TYPE_DRAFT -> MessageDirection.OUTGOING to MessageStatus.DRAFT
        SmsColumns.TYPE_OUTBOX, SmsColumns.TYPE_QUEUED -> MessageDirection.OUTGOING to MessageStatus.SENDING
        SmsColumns.TYPE_FAILED -> MessageDirection.OUTGOING to MessageStatus.FAILED
        else -> null
    }

private fun mmsState(box: Int): Pair<MessageDirection, MessageStatus>? =
    when (box) {
        SmsColumns.MMS_BOX_INBOX -> MessageDirection.INCOMING to MessageStatus.RECEIVED
        SmsColumns.MMS_BOX_SENT -> MessageDirection.OUTGOING to MessageStatus.SENT
        SmsColumns.MMS_BOX_DRAFTS -> MessageDirection.OUTGOING to MessageStatus.DRAFT
        SmsColumns.MMS_BOX_OUTBOX -> MessageDirection.OUTGOING to MessageStatus.SENDING
        SmsColumns.MMS_BOX_FAILED -> MessageDirection.OUTGOING to MessageStatus.FAILED
        else -> null
    }

private fun Cursor.longOf(column: String): Long = getLong(getColumnIndexOrThrow(column))

private fun Cursor.longOrZero(column: String): Long {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getLong(index) else 0L
}

private fun Cursor.intOrZero(
    column: String,
    default: Int = 0,
): Int {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getInt(index) else default
}

private fun Cursor.intOrNull(column: String): Int? {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getInt(index) else null
}

private fun Cursor.stringOrNull(column: String): String? {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getString(index) else null
}
