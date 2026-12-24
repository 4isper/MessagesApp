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

/** id ветки из ключа черновика или выбора SIM; `null` для ключа-адреса нового чата. */
fun threadIdOfKey(key: String): Long? =
    if (key.startsWith(THREAD_PREFIX)) key.removePrefix(THREAD_PREFIX).toLongOrNull() else null

private const val THREAD_PREFIX = "thread:"
