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
 * Отбирает вложения выбранной категории и периода, сохраняя порядок «новые сверху».
 * Период — скользящее окно от [nowMillis]; записи без даты в окна не попадают.
 */
fun filterMedia(
    items: List<MediaEntry>,
    filter: MediaFilter,
    period: MediaPeriod = MediaPeriod.ALL,
    nowMillis: Long = 0L,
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
    if (period == MediaPeriod.ALL) return byType
    val cutoffMillis = nowMillis - period.windowMillis
    return byType.filter { entry -> entry.item.dateMillis >= cutoffMillis }
}

private const val MILLIS_PER_DAY = 86_400_000L
private const val DAYS_PER_WEEK = 7L
private const val DAYS_PER_MONTH = 30L
private const val DAYS_PER_YEAR = 365L
