package com.m4isper.messagesapp.domain.conversations

/** Подмешивает пересланный текст в черновик получателя, не теряя уже набранное. */
fun mergeDraftPrefill(
    stored: String,
    prefill: String?,
): String {
    if (prefill.isNullOrBlank()) return stored
    return if (stored.isBlank()) prefill else stored.trimEnd() + "\n" + prefill
}
