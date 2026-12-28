package com.m4isper.messagesapp.data.sms

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.model.VCard
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Поиск по тексту SMS/MMS и выгрузка сообщений для локального JSON-бэкапа. */
@Inject
@SingleIn(AppScope::class)
@Suppress("TooManyFunctions") // Осознанно: поиск и выгрузка бэкапа живут в одном источнике.
class SmsSearchDataSource(
    private val context: Context,
) {
    private val resolver: ContentResolver
        get() = context.contentResolver

    /** Поиск по SMS и текстовым/тема-полям MMS во всех ветках; новые сверху, не больше [limit]. */
    fun searchSms(
        query: String,
        limit: Int,
    ): List<SearchMessageHit> {
        if (limit <= 0) return emptyList()
        val pattern = "%${query.escapeSqlLike()}%"
        val hits = mutableListOf<SearchMessageHit>()
        searchSmsTable(pattern, limit, hits)
        searchMmsSubjects(pattern, limit, hits)
        searchMmsParts(pattern, limit, hits)
        return hits
            .sortedWith(compareByDescending<SearchMessageHit> { it.timestampMillis }.thenByDescending { it.messageKey })
            .take(limit)
    }

    /** Все SMS и MMS (тема + текстовые части) для локального экспорта. */
    fun loadBackupMessages(threadIds: Set<Long>? = null): List<BackupMessage> {
        if (threadIds != null && threadIds.isEmpty()) return emptyList()
        val messages = mutableListOf<BackupMessage>()
        loadBackupSms(messages, threadIds)
        loadBackupMms(messages, threadIds)
        return messages.sortedBy { it.timestampMillis }
    }

    private fun searchSmsTable(
        pattern: String,
        limit: Int,
        into: MutableList<SearchMessageHit>,
    ) {
        val projection =
            arrayOf(
                SmsColumns.ID,
                SmsColumns.THREAD_ID,
                SmsColumns.ADDRESS,
                SmsColumns.BODY,
                SmsColumns.DATE,
                SmsColumns.TYPE,
                SmsColumns.READ,
            )
        querySafely(
            resolver = resolver,
            uri = SmsUris.SMS,
            projection = projection,
            selection = "(${SmsColumns.BODY} LIKE ? ESCAPE '\\' OR ${SmsColumns.ADDRESS} LIKE ? ESCAPE '\\')",
            args = arrayOf(pattern, pattern),
            sort = "${SmsColumns.DATE} DESC, ${SmsColumns.ID} DESC",
            onCursor = { cursor ->
                while (cursor.moveToNext() && into.size < limit) {
                    into +=
                        SearchMessageHit(
                            threadId = cursor.longAt(SmsColumns.THREAD_ID),
                            messageKey = "sms-${cursor.longAt(SmsColumns.ID)}",
                            address = cursor.stringAt(SmsColumns.ADDRESS),
                            body = cursor.stringAt(SmsColumns.BODY),
                            timestampMillis = cursor.longAt(SmsColumns.DATE),
                            isRead = cursor.intAt(SmsColumns.READ) != 0,
                        )
                }
            },
        )
    }

    private fun searchMmsSubjects(
        pattern: String,
        limit: Int,
        into: MutableList<SearchMessageHit>,
    ) {
        if (into.count { it.isMms } >= limit) return
        val projection =
            arrayOf(
                SmsColumns.ID,
                SmsColumns.THREAD_ID,
                SmsColumns.DATE,
                SmsColumns.MMS_MESSAGE_BOX,
                SmsColumns.MMS_SUBJECT,
                SmsColumns.READ,
            )
        querySafely(
            resolver = resolver,
            uri = SmsUris.MMS,
            projection = projection,
            selection = "${SmsColumns.MMS_SUBJECT} LIKE ? ESCAPE '\\'",
            args = arrayOf(pattern),
            sort = "${SmsColumns.DATE} DESC",
            onCursor = { cursor ->
                while (cursor.moveToNext() && into.count { it.isMms } < limit) {
                    val id = cursor.longAt(SmsColumns.ID)
                    val key = "mms-$id"
                    if (into.any { hit -> hit.messageKey == key }) continue
                    val subject = cursor.stringAt(SmsColumns.MMS_SUBJECT)
                    into +=
                        mmsHit(
                            id = id,
                            threadId = cursor.longAt(SmsColumns.THREAD_ID),
                            box = cursor.intAt(SmsColumns.MMS_MESSAGE_BOX),
                            body = mmsBody(id, subject),
                            timestampMillis = cursor.longAt(SmsColumns.DATE) * MILLIS_PER_SECOND,
                            isRead = cursor.intAt(SmsColumns.READ) != 0,
                        )
                }
            },
        )
    }

    private fun searchMmsParts(
        pattern: String,
        limit: Int,
        into: MutableList<SearchMessageHit>,
    ) {
        if (into.count { it.isMms } >= limit) return
        querySafely(
            resolver = resolver,
            uri = SmsUris.MMS_PART,
            projection = arrayOf(PART_MID, PART_TEXT),
            selection = "$PART_CT LIKE 'text/%' AND $PART_TEXT LIKE ? ESCAPE '\\'",
            args = arrayOf(pattern),
            sort = null,
            onCursor = { cursor ->
                while (cursor.moveToNext() && into.count { it.isMms } < limit) {
                    val mid = cursor.longAt(PART_MID)
                    val key = "mms-$mid"
                    val meta = if (mid > 0 && into.none { hit -> hit.messageKey == key }) mmsMeta(mid) else null
                    if (meta != null) {
                        into +=
                            mmsHit(
                                id = mid,
                                threadId = meta.threadId,
                                box = meta.box,
                                body = mergeSubjectAndText(meta.subject, cursor.stringAt(PART_TEXT)),
                                timestampMillis = meta.dateMillis,
                                isRead = meta.read,
                            )
                    }
                }
            },
        )
    }

    private fun mmsHit(
        id: Long,
        threadId: Long,
        box: Int,
        body: String,
        timestampMillis: Long,
        isRead: Boolean,
    ): SearchMessageHit {
        val flags = loadMmsAttachmentFlags(resolver, id)
        return SearchMessageHit(
            threadId = threadId,
            messageKey = "mms-$id",
            address = mmsAddress(id, box),
            body = body,
            timestampMillis = timestampMillis,
            isMms = true,
            isRead = isRead,
            hasAttachment = flags.hasAttachment,
            hasPhoto = flags.hasPhoto,
        )
    }

    private fun loadBackupSms(
        into: MutableList<BackupMessage>,
        allowedThreads: Set<Long>?,
    ) {
        val projection =
            arrayOf(
                SmsColumns.THREAD_ID,
                SmsColumns.ADDRESS,
                SmsColumns.BODY,
                SmsColumns.DATE,
                SmsColumns.TYPE,
                SmsColumns.READ,
            )
        querySafely(
            resolver = resolver,
            uri = SmsUris.SMS,
            projection = projection,
            selection = null,
            args = null,
            sort = "${SmsColumns.DATE} ASC, ${SmsColumns.ID} ASC",
            onCursor = { cursor ->
                while (cursor.moveToNext()) {
                    if (allowedThreads != null && cursor.longAt(SmsColumns.THREAD_ID) !in allowedThreads) continue
                    into +=
                        BackupMessage(
                            address = cursor.stringAt(SmsColumns.ADDRESS),
                            body = cursor.stringAt(SmsColumns.BODY),
                            timestampMillis = cursor.longAt(SmsColumns.DATE),
                            outgoing = cursor.intAt(SmsColumns.TYPE) != SmsColumns.TYPE_INBOX,
                            read = cursor.intAt(SmsColumns.READ) != 0,
                            threadId = cursor.longAt(SmsColumns.THREAD_ID),
                        )
                }
            },
        )
    }

    private fun loadBackupMms(
        into: MutableList<BackupMessage>,
        allowedThreads: Set<Long>?,
    ) {
        val projection =
            arrayOf(
                SmsColumns.ID,
                SmsColumns.THREAD_ID,
                SmsColumns.DATE,
                SmsColumns.MMS_MESSAGE_BOX,
                SmsColumns.READ,
                SmsColumns.MMS_SUBJECT,
            )
        querySafely(
            resolver = resolver,
            uri = SmsUris.MMS,
            projection = projection,
            selection = null,
            args = null,
            sort = "${SmsColumns.DATE} ASC",
            onCursor = { cursor ->
                val idIndex = cursor.getColumnIndex(SmsColumns.ID)
                if (idIndex < 0) return@querySafely
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIndex)
                    val threadId = cursor.longAt(SmsColumns.THREAD_ID)
                    if (allowedThreads != null && threadId !in allowedThreads) continue
                    if (id > 0) appendBackupMms(into, cursor, id, threadId)
                }
            },
        )
    }

    private fun appendBackupMms(
        into: MutableList<BackupMessage>,
        cursor: android.database.Cursor,
        id: Long,
        threadId: Long,
    ) {
        val box = cursor.intAt(SmsColumns.MMS_MESSAGE_BOX)
        into +=
            BackupMessage(
                address = mmsAddress(id, box),
                body = mmsBody(id, cursor.stringAt(SmsColumns.MMS_SUBJECT)),
                timestampMillis = cursor.longAt(SmsColumns.DATE) * MILLIS_PER_SECOND,
                outgoing = box != SmsColumns.MMS_BOX_INBOX,
                read = cursor.intAt(SmsColumns.READ) != 0,
                isMms = true,
                attachments = loadMmsAttachments(resolver, id),
                threadId = threadId,
            )
    }

    private fun mmsMeta(mmsId: Long): MmsMeta? {
        var result: MmsMeta? = null
        querySafely(
            resolver = resolver,
            uri = SmsUris.MMS,
            projection =
                arrayOf(
                    SmsColumns.ID,
                    SmsColumns.THREAD_ID,
                    SmsColumns.DATE,
                    SmsColumns.MMS_MESSAGE_BOX,
                    SmsColumns.MMS_SUBJECT,
                    SmsColumns.READ,
                ),
            selection = "${SmsColumns.ID} = ?",
            args = arrayOf(mmsId.toString()),
            sort = null,
            onCursor = { cursor ->
                if (cursor.moveToFirst()) {
                    result =
                        MmsMeta(
                            threadId = cursor.longAt(SmsColumns.THREAD_ID),
                            dateMillis = cursor.longAt(SmsColumns.DATE) * MILLIS_PER_SECOND,
                            box = cursor.intAt(SmsColumns.MMS_MESSAGE_BOX),
                            subject = cursor.stringAt(SmsColumns.MMS_SUBJECT),
                            read = cursor.intAt(SmsColumns.READ) != 0,
                        )
                }
            },
        )
        return result
    }

    private fun mmsBody(
        mmsId: Long,
        subject: String,
    ): String = mergeSubjectAndText(subject, mmsText(mmsId))

    private fun mmsText(mmsId: Long): String {
        val parts = mutableListOf<String>()
        querySafely(
            resolver = resolver,
            uri = SmsUris.MMS_PART,
            projection = arrayOf(PART_CT, PART_TEXT),
            selection = "$PART_MID = ? AND $PART_CT LIKE 'text/%'",
            args = arrayOf(mmsId.toString()),
            sort = null,
            onCursor = { cursor ->
                while (cursor.moveToNext()) {
                    // vCard — вложение (едет в экспорт отдельной частью), а не текст тела.
                    if (!VCard.looksLikeVCard(cursor.stringAt(PART_CT))) {
                        cursor
                            .stringAt(PART_TEXT)
                            .trim()
                            .takeIf { it.isNotEmpty() }
                            ?.let(parts::add)
                    }
                }
            },
        )
        return parts.joinToString(separator = "\n")
    }

    /** Адрес отправителя (входящее) или получателя (исходящее) из таблицы адресов MMS. */
    private fun mmsAddress(
        mmsId: Long,
        box: Int,
    ): String {
        val preferredType = if (box == SmsColumns.MMS_BOX_INBOX) MMS_ADDR_FROM else MMS_ADDR_TO
        val addresses = mutableListOf<Pair<Int, String>>()
        querySafely(
            resolver = resolver,
            uri = SmsUris.mmsAddr(mmsId),
            projection = arrayOf(MMS_ADDR_ADDRESS, MMS_ADDR_TYPE),
            selection = null,
            args = null,
            sort = null,
            onCursor = { cursor ->
                while (cursor.moveToNext()) {
                    val address = cursor.stringAt(MMS_ADDR_ADDRESS)
                    if (address.isNotBlank()) addresses += cursor.intAt(MMS_ADDR_TYPE) to address
                }
            },
        )
        return addresses.firstOrNull { it.first == preferredType }?.second
            ?: addresses.firstOrNull()?.second.orEmpty()
    }

    private data class MmsMeta(
        val threadId: Long,
        val dateMillis: Long,
        val box: Int,
        val subject: String,
        val read: Boolean,
    )

    private companion object {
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

private fun Cursor.stringAt(column: String): String {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getString(index).orEmpty() else ""
}

private fun Cursor.longAt(column: String): Long {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getLong(index) else 0L
}

private fun Cursor.intAt(column: String): Int {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getInt(index) else 0
}

private fun querySafely(
    resolver: ContentResolver,
    uri: android.net.Uri,
    projection: Array<String>,
    selection: String?,
    args: Array<String>?,
    sort: String?,
    onCursor: (Cursor) -> Unit,
) {
    try {
        resolver.query(uri, projection, selection, args, sort)?.use(onCursor)
    } catch (e: SecurityException) {
        Log.w(TAG, "Message table $uri is not allowed", e)
    } catch (e: IllegalArgumentException) {
        Log.w(TAG, "Message table $uri is unavailable", e)
    }
}

internal fun mergeSubjectAndText(
    subject: String,
    text: String,
): String =
    listOf(subject.trim(), text.trim())
        .filter { it.isNotEmpty() }
        .joinToString(separator = "\n")

private fun String.escapeSqlLike(): String =
    buildString {
        for (ch in this@escapeSqlLike) {
            when (ch) {
                '\\', '%', '_' -> append('\\').append(ch)
                else -> append(ch)
            }
        }
    }

private const val TAG = "SmsSearchDataSource"

/** Признаки вложений MMS: есть нетекстовая часть и есть ли среди них фото. */
internal data class MmsAttachmentFlags(
    val hasAttachment: Boolean,
    val hasPhoto: Boolean,
)

/** Сканирует части MMS: нетекстовая (кроме SMIL) — вложение, тип `image/…` — фото. */
internal fun loadMmsAttachmentFlags(
    resolver: ContentResolver,
    mmsId: Long,
): MmsAttachmentFlags {
    var hasAttachment = false
    var hasPhoto = false
    querySafely(
        resolver = resolver,
        uri = SmsUris.MMS_PART,
        projection = arrayOf(MMS_PART_CT),
        selection = "$MMS_PART_MID = ?",
        args = arrayOf(mmsId.toString()),
        sort = null,
        onCursor = { cursor ->
            while (cursor.moveToNext() && !hasPhoto) {
                val contentType = cursor.stringAt(MMS_PART_CT).trim().lowercase()
                val isText = contentType.startsWith("text/") && !VCard.looksLikeVCard(contentType)
                if (contentType.isNotEmpty() && !isText && contentType != SMIL_TYPE) {
                    hasAttachment = true
                }
                if (contentType.startsWith("image/")) hasPhoto = true
            }
        },
    )
    return MmsAttachmentFlags(hasAttachment = hasAttachment || hasPhoto, hasPhoto = hasPhoto)
}

/**
 * Вложения MMS для экспорта: нетекстовые части (кроме SMIL) и vCard. У vCard,
 * сохранённой провайдером в колонке `text`, содержимое берётся оттуда же.
 */
private fun loadMmsAttachments(
    resolver: ContentResolver,
    mmsId: Long,
): List<BackupAttachment> {
    val attachments = mutableListOf<BackupAttachment>()
    querySafely(
        resolver = resolver,
        uri = SmsUris.MMS_PART,
        projection = arrayOf("_id", MMS_PART_CT, PART_NAME, MMS_PART_TEXT),
        selection = "$MMS_PART_MID = ?",
        args = arrayOf(mmsId.toString()),
        sort = null,
        onCursor = { cursor ->
            while (cursor.moveToNext()) {
                val partId = cursor.getLong(0)
                val contentType =
                    cursor
                        .getString(1)
                        .orEmpty()
                        .trim()
                        .lowercase()
                val name = cursor.getString(2).orEmpty().trim()
                val isVCard = VCard.looksLikeVCard(contentType, name)
                val skip =
                    contentType.isEmpty() || contentType == SMIL_TYPE || (contentType.startsWith("text/") && !isVCard)
                if (!skip && partId > 0) {
                    val inlineText = cursor.stringAt(MMS_PART_TEXT).trim()
                    val dataBase64 =
                        readPartBase64(resolver, partId)
                            ?: inlineText.takeIf { isVCard && it.isNotEmpty() }?.toByteArray()?.let(::encodeBase64)
                    attachments += BackupAttachment(contentType, name, dataBase64)
                }
            }
        },
    )
    return attachments
}

/** Содержимое части MMS в base64; слишком большие или недоступные части пропускаются. */
private fun readPartBase64(
    resolver: ContentResolver,
    partId: Long,
): String? =
    runCatching {
        resolver
            .openInputStream(Uri.parse("$MMS_PART_URI_PREFIX/$partId"))
            ?.use { input -> input.readAtMost(MAX_BACKUP_ATTACHMENT_BYTES)?.let(::encodeBase64) }
    }.onFailure { error -> Log.w(TAG, "MMS part $partId is unreadable for backup", error) }
        .getOrNull()

private fun encodeBase64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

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

private const val PART_NAME = "name"
private const val MMS_PART_CT = "ct"
private const val MMS_PART_MID = "mid"
private const val MMS_PART_TEXT = "text"
private const val SMIL_TYPE = "application/smil"
private const val MMS_PART_URI_PREFIX = "content://mms/part"
private const val MAX_BACKUP_ATTACHMENT_BYTES = 4 * 1024 * 1024
private const val READ_BUFFER = 8 * 1024
