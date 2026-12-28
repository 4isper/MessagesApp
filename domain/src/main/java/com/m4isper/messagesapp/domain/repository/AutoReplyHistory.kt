package com.m4isper.messagesapp.domain.repository

/** История автоответов: время последнего ответа адресату и число ответов за сутки. */
interface AutoReplyHistory {
    suspend fun lastReplyAt(address: String): Long

    suspend fun countSince(sinceMillis: Long): Int

    suspend fun record(
        address: String,
        atMillis: Long,
    )
}
