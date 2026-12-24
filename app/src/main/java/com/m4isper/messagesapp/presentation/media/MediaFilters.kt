package com.m4isper.messagesapp.presentation.media

import com.m4isper.messagesapp.domain.model.MediaItem

/** Фильтр витрины вложений: всё, только фото, аудио или прочие файлы. */
enum class MediaFilter {
    ALL,
    IMAGES,
    AUDIO,
    FILES,
}

/** Вложение вместе с названием переписки, из которой оно пришло. */
data class MediaEntry(
    val item: MediaItem,
    val chatTitle: String,
)

/** Отбирает вложения выбранной категории, сохраняя порядок «новые сверху». */
fun filterMedia(
    items: List<MediaEntry>,
    filter: MediaFilter,
): List<MediaEntry> =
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
