package com.m4isper.messagesapp.domain.model

/** Размер текста сообщений в переписке: множитель к системному масштабу шрифта. */
enum class ChatTextSize(
    val scale: Float,
) {
    SMALL(SMALL_SCALE),
    NORMAL(NORMAL_SCALE),
    LARGE(LARGE_SCALE),
}

private const val SMALL_SCALE = 0.9f
private const val NORMAL_SCALE = 1.0f
private const val LARGE_SCALE = 1.2f
