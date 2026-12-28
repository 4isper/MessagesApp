package com.m4isper.messagesapp.domain.model

/** Слайд входящей MMS из SMIL: фото, подпись и длительность показа. */
data class MmsSlide(
    /** `_id` части-картинки в провайдере; `null` — слайд только с текстом. */
    val imagePartId: Long? = null,
    val caption: String = "",
    val durationMillis: Long = DEFAULT_DURATION_MILLIS,
) {
    companion object {
        const val DEFAULT_DURATION_MILLIS = 4_000L
        const val MIN_DURATION_MILLIS = 500L
        const val MAX_DURATION_MILLIS = 30_000L
    }
}
