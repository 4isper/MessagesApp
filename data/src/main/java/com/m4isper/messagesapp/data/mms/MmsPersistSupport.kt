package com.m4isper.messagesapp.data.mms

import com.m4isper.messagesapp.domain.model.MmsPartData

internal const val MMS_TEXT_PLAIN = "text/plain"
internal const val MMS_SMIL_TYPE = "application/smil"

internal fun normalizeMmsContentType(contentType: String): String {
    val normalized = contentType.trim().lowercase()
    return if (normalized == LEGACY_JPEG_TYPE) JPEG_TYPE else normalized
}

internal fun mmsBodyOf(parts: List<MmsPartData>): String =
    parts
        .filter { part -> part.contentType == MMS_TEXT_PLAIN }
        .mapNotNull { part -> part.text?.trim() }
        .filter { text -> text.isNotEmpty() }
        .joinToString(separator = "\n")

internal fun mmsPayloadSize(parts: List<MmsPartData>): Long =
    parts.sumOf { part -> (part.data?.size ?: 0).toLong() + (part.text?.length ?: 0).toLong() }

internal fun isMmsTextOnly(parts: List<MmsPartData>): Boolean =
    parts.size <= TEXT_ONLY_MAX_PARTS &&
        parts.all { part -> part.contentType == MMS_TEXT_PLAIN || part.contentType == MMS_SMIL_TYPE }

internal fun currentEpochSeconds(): Long = System.currentTimeMillis() / MILLIS_PER_SECOND

private const val TEXT_ONLY_MAX_PARTS = 2
private const val LEGACY_JPEG_TYPE = "image/jpg"
private const val JPEG_TYPE = "image/jpeg"
private const val MILLIS_PER_SECOND = 1000L
