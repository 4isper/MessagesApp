package com.m4isper.messagesapp.data.mms

import com.m4isper.messagesapp.data.mmslib.pdu.EncodedStringValue
import com.m4isper.messagesapp.data.mmslib.pdu.PduPart
import com.m4isper.messagesapp.domain.model.MmsPartData

/** Части MMS, которые хранятся в провайдере inline в колонке text, а не файлом. */
internal val INLINE_TEXT_TYPES = setOf("text/plain", "text/html", "application/smil")

internal fun mmsAscii(bytes: ByteArray): String = String(bytes, Charsets.ISO_8859_1)

internal fun ByteArray.mmsHex(): String =
    buildString(size * 2) {
        for (byte in this@mmsHex) {
            val value = byte.toInt() and HEX_BYTE_MASK
            append(HEX_DIGITS[value ushr BITS_PER_HEX_DIGIT])
            append(HEX_DIGITS[value and LOW_NIBBLE_MASK])
        }
    }

internal fun decodeMmsText(
    charset: Int,
    data: ByteArray,
): String =
    if (charset > 0) {
        runCatching { EncodedStringValue(charset, data).string }.getOrNull() ?: String(data, Charsets.UTF_8)
    } else {
        String(data, Charsets.UTF_8)
    }

internal fun mmsFileName(part: PduPart): String {
    val fromHeader =
        part.filename?.let { String(it, Charsets.UTF_8).trim() }.orEmpty().ifEmpty {
            part.name?.let { String(it, Charsets.UTF_8).trim() }.orEmpty()
        }
    val fromLocation =
        part.contentLocation
            ?.let(::mmsAscii)
            .orEmpty()
            .trim()
            .substringAfterLast('/')
    return fromHeader.ifEmpty { fromLocation }.trim()
}

internal fun mmsPartOf(part: PduPart): MmsPartData? {
    val contentType =
        part.contentType
            ?.let(::mmsAscii)
            .orEmpty()
            .trim()
            .lowercase()
    val data = part.data
    val usable = contentType.isNotEmpty() && data != null && data.isNotEmpty()
    return if (!usable) {
        null
    } else {
        val inline = contentType in INLINE_TEXT_TYPES
        MmsPartData(
            contentType = contentType,
            fileName = mmsFileName(part),
            contentId =
                part.contentId
                    ?.let(::mmsAscii)
                    .orEmpty()
                    .trim(),
            contentLocation =
                part.contentLocation
                    ?.let(::mmsAscii)
                    .orEmpty()
                    .trim(),
            text = if (inline) decodeMmsText(part.charset, data) else null,
            data = if (inline) null else data,
        )
    }
}

private const val HEX_BYTE_MASK = 0xFF
private const val LOW_NIBBLE_MASK = 0x0F
private const val BITS_PER_HEX_DIGIT = 4
private const val HEX_DIGITS = "0123456789abcdef"
