package com.m4isper.messagesapp.domain.mms

import com.m4isper.messagesapp.domain.model.MmsSlide

/** Часть MMS для сопоставления с ссылками SMIL (`src="cid:..."`, имя файла, location). */
data class SmilPart(
    val partId: Long,
    val contentType: String = "",
    val contentId: String = "",
    val contentLocation: String = "",
    val fileName: String = "",
    val text: String = "",
)

/**
 * Разбирает SMIL-презентацию входящей MMS: каждый `<par>` становится слайдом,
 * картинка ищется среди частей по `cid`, location или имени файла, подпись берётся
 * из текстовой части, `dur` переводится в миллисекунды. Нераспознанные слайды
 * пропускаются; без единого слайда возвращается пустой список.
 */
fun parseSmilSlides(
    smilXml: String,
    parts: List<SmilPart>,
): List<MmsSlide> {
    if (smilXml.isBlank()) return emptyList()
    return SMIL_PAR
        .findAll(smilXml)
        .mapNotNull { match -> slideOf(match.value, parts) }
        .toList()
}

private fun slideOf(
    par: String,
    parts: List<SmilPart>,
): MmsSlide? {
    val image = IMG_TAG.find(par)?.let { tag -> srcOf(tag.value)?.let { src -> resolvePart(src, parts) } }
    val text = textOf(par, parts)
    if (image == null && text.isEmpty()) return null
    return MmsSlide(
        imagePartId = image?.partId,
        caption = text,
        durationMillis = durationOf(par),
    )
}

private fun textOf(
    par: String,
    parts: List<SmilPart>,
): String {
    val open = TEXT_TAG.find(par)?.value ?: return ""
    val src = srcOf(open)
    return if (src != null) resolvePart(src, parts)?.text?.trim().orEmpty() else inlineTextAfter(par)
}

private fun inlineTextAfter(par: String): String {
    val match = TEXT_TAG.find(par) ?: return ""
    val end = par.indexOf("</text>", match.range.last, ignoreCase = true)
    return if (end < 0) "" else par.substring(match.range.last + 1, end).trim()
}

private fun srcOf(tag: String): String? =
    SRC_ATTR
        .find(tag)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

private fun resolvePart(
    rawSrc: String,
    parts: List<SmilPart>,
): SmilPart? {
    val source = normalizeSource(rawSrc)
    if (source.isEmpty()) return null
    return parts.firstOrNull { part -> part.matches(source) }
}

private fun SmilPart.matches(source: String): Boolean {
    val candidates =
        listOf(
            contentId,
            contentLocation,
            fileName,
            contentLocation.substringAfterLast('/'),
            fileName.substringAfterLast('/'),
        )
    return candidates.any { candidate ->
        val normalized = normalizeSource(candidate)
        normalized.isNotEmpty() &&
            (
                normalized.equals(source, ignoreCase = true) ||
                    normalized.substringAfterLast('/').equals(source.substringAfterLast('/'), ignoreCase = true)
            )
    }
}

private fun normalizeSource(raw: String): String =
    raw
        .trim()
        .removeSurrounding("<", ">")
        .removeSurrounding("\"")
        .removePrefix("cid:")
        .trim()

private fun durationOf(par: String): Long {
    val raw =
        DUR_ATTR
            .find(par)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.lowercase()
    val millis =
        raw?.let { value ->
            when {
                value.endsWith("ms") -> value.removeSuffix("ms").toLongOrNull()
                value.endsWith("s") -> value.removeSuffix("s").toLongOrNull()?.times(MILLIS_PER_SECOND)
                else -> value.toLongOrNull()
            }
        }
    return (millis ?: MmsSlide.DEFAULT_DURATION_MILLIS)
        .coerceIn(MmsSlide.MIN_DURATION_MILLIS, MmsSlide.MAX_DURATION_MILLIS)
}

private const val MILLIS_PER_SECOND = 1000L
private val SMIL_PAR = Regex("<par\\b[^>]*>.*?</par>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val IMG_TAG = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
private val TEXT_TAG = Regex("<text\\b[^>]*>", RegexOption.IGNORE_CASE)
private val SRC_ATTR = Regex("src\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
private val DUR_ATTR = Regex("dur\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
