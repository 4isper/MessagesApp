package com.m4isper.messagesapp.presentation.media

import com.m4isper.messagesapp.domain.model.MediaItem

/** Фильтр витрины вложений: всё, только фото, аудио или прочие файлы. */
enum class MediaFilter {
    ALL,
    IMAGES,
    AUDIO,
    FILES,
}

/** Период витрины по дате MMS: за всё время, сутки, неделю, месяц или год. */
enum class MediaPeriod(
    val windowMillis: Long,
) {
    ALL(0L),
    DAY(MILLIS_PER_DAY),
    WEEK(MILLIS_PER_DAY * DAYS_PER_WEEK),
    MONTH(MILLIS_PER_DAY * DAYS_PER_MONTH),
    YEAR(MILLIS_PER_DAY * DAYS_PER_YEAR),
}

/** Вложение вместе с названием переписки, из которой оно пришло. */
data class MediaEntry(
    val item: MediaItem,
    val chatTitle: String,
)

/**
 * Отбирает вложения выбранной категории, периода и поисковой строки, сохраняя порядок
 * «новые сверху». Период — скользящее окно от [nowMillis] (записи без даты в окна не
 * попадают), [query] ищет по имени файла, типу содержимого и названию чата без учёта регистра.
 */
fun filterMedia(
    items: List<MediaEntry>,
    filter: MediaFilter,
    period: MediaPeriod = MediaPeriod.ALL,
    nowMillis: Long = 0L,
    query: String = "",
): List<MediaEntry> {
    val byType =
        when (filter) {
            MediaFilter.ALL -> items
            MediaFilter.IMAGES -> items.filter { entry -> entry.item.attachment.isImage }
            MediaFilter.AUDIO -> items.filter { entry -> entry.item.attachment.isAudio }
            MediaFilter.FILES ->
                items.filter { entry ->
                    val attachment = entry.item.attachment
                    !attachment.isImage && !attachment.isAudio
                }
        }
    val needle = query.trim().lowercase()
    return byType
        .filter { entry ->
            period == MediaPeriod.ALL || entry.item.dateMillis >= nowMillis - period.windowMillis
        }.filter { entry -> needle.isEmpty() || entry.matchesQuery(needle) }
}

private fun MediaEntry.matchesQuery(needle: String): Boolean =
    item.fileName.lowercase().contains(needle) ||
        item.contentType.lowercase().contains(needle) ||
        chatTitle.lowercase().contains(needle)

private const val MILLIS_PER_DAY = 86_400_000L
private const val DAYS_PER_WEEK = 7L
private const val DAYS_PER_MONTH = 30L
private const val DAYS_PER_YEAR = 365L
