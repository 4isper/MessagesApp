package com.m4isper.messagesapp.domain.conversations

/**
 * Ключ черновика: у существующего диалога — ветка, у нового сообщения —
 * номер получателя. Номер нормализуется только обрезкой и регистром,
 * чтобы черновик нашёлся при том же вводе.
 */
fun draftKey(
    threadId: Long?,
    address: String?,
): String =
    if (threadId != null && threadId > 0) {
        "thread:$threadId"
    } else {
        "address:${address.orEmpty().trim().lowercase()}"
    }
