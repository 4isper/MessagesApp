package com.m4isper.messagesapp.domain.conversations

/**
 * Ключ выбора SIM для диалога: тот же, что у черновика — ветка для существующего
 * диалога и адрес для нового, чтобы выбор не потерялся до создания ветки.
 */
fun simKey(
    threadId: Long?,
    address: String?,
): String = draftKey(threadId, address)
