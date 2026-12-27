package com.m4isper.messagesapp.presentation.common.contacts

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.m4isper.messagesapp.domain.model.MmsAttachment
import com.m4isper.messagesapp.domain.model.VCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/** Максимум байт vCard-части: карточка с фото укладывается с запасом, чужой мусор отсекается. */
internal const val MAX_V_CARD_BYTES = 512 * 1024

/** Открыть полученную vCard-часть MMS: копия `.vcf` в кэше → «Контакты» или система. */
suspend fun openMmsVCard(
    context: Context,
    attachment: MmsAttachment,
): Boolean {
    val uri = prepareMmsVCard(context, attachment) ?: return false
    return openVCard(context, uri)
}

/** Копирует байты части MMS в кэш как `.vcf` и отдаёт FileProvider-URI для чтения. */
internal suspend fun prepareMmsVCard(
    context: Context,
    attachment: MmsAttachment,
): Uri? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readVCardBytes(context, attachment.partId) ?: return@runCatching null
            if (!looksLikeVCard(bytes)) return@runCatching null
            val dir = File(context.cacheDir, SHARED_DIR).apply { mkdirs() }
            val file = File(dir, "vcard_${attachment.partId}.${VCard.FILE_EXTENSION}")
            file.writeBytes(bytes)
            FileProvider.getUriForFile(context, "${context.packageName}.$MMS_FILES_SUFFIX", file)
        }.getOrNull()
    }

private fun readVCardBytes(
    context: Context,
    partId: Long,
): ByteArray? = readPartStream(context, partId) ?: readInlineText(context, partId)

private fun readPartStream(
    context: Context,
    partId: Long,
): ByteArray? =
    runCatching {
        context.contentResolver
            .openInputStream(Uri.parse("$MMS_PART_URI_PREFIX/$partId"))
            ?.use { input -> readAtMost(input, MAX_V_CARD_BYTES) }
    }.getOrNull()

/**
 * Часть, которую провайдер хранит не файлом, а текстом в колонке `text`
 * (так AOSP сохраняет текстовые части): потока у неё нет, читаем саму колонку.
 */
private fun readInlineText(
    context: Context,
    partId: Long,
): ByteArray? =
    runCatching {
        context.contentResolver
            .query(Uri.parse("$MMS_PART_URI_PREFIX/$partId"), arrayOf(PART_TEXT_COLUMN), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) {
                    cursor.getString(0)?.toByteArray(Charsets.UTF_8)
                } else {
                    null
                }
            }
    }.getOrNull()?.takeIf { it.isNotEmpty() && it.size <= MAX_V_CARD_BYTES }

private fun readAtMost(
    input: InputStream,
    limit: Int,
): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(BUFFER_SIZE)
    var total = 0
    var read = input.read(buffer)
    while (read >= 0) {
        total += read
        if (total > limit) return null
        output.write(buffer, 0, read)
        read = input.read(buffer)
    }
    return output.toByteArray().takeIf { it.isNotEmpty() }
}

/** Допускаем BOM и ведущие пробелы: карточка всё равно должна начинаться с `BEGIN:VCARD`. */
private fun looksLikeVCard(bytes: ByteArray): Boolean {
    val head = String(bytes, 0, minOf(bytes.size, HEAD_BYTES), Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
    return head.startsWith(BEGIN_MARKER, ignoreCase = true)
}

private const val SHARED_DIR = "shared"
private const val MMS_FILES_SUFFIX = "mmsfiles"
private const val MMS_PART_URI_PREFIX = "content://mms/part"
private const val PART_TEXT_COLUMN = "text"
private const val BEGIN_MARKER = "BEGIN:VCARD"
private const val BUFFER_SIZE = 8 * 1024
private const val HEAD_BYTES = 64
