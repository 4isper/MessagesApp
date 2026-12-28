package com.m4isper.messagesapp.domain.model

private const val ECONOMY_MAX_DIMENSION = 960
private const val ECONOMY_JPEG_QUALITY = 65
private const val STANDARD_MAX_DIMENSION = 1280
private const val STANDARD_JPEG_QUALITY = 82
private const val HIGH_MAX_DIMENSION = 1920
private const val HIGH_JPEG_QUALITY = 92

/** Пресеты сжатия фото для исходящих MMS: длинная сторона и качество JPEG. */
enum class MmsQuality(
    val maxDimension: Int,
    val jpegQuality: Int,
) {
    ECONOMY(ECONOMY_MAX_DIMENSION, ECONOMY_JPEG_QUALITY),
    STANDARD(STANDARD_MAX_DIMENSION, STANDARD_JPEG_QUALITY),
    HIGH(HIGH_MAX_DIMENSION, HIGH_JPEG_QUALITY),
    ;

    companion object {
        /** Неизвестное или отсутствующее значение откатывается к стандарту. */
        fun fromName(name: String?): MmsQuality = entries.firstOrNull { it.name == name } ?: STANDARD
    }
}
