package com.m4isper.messagesapp.domain.model

/** Одна часть входящего SMS; multipart-сообщение приходит несколькими частями. */
data class IncomingSmsPart(
    val address: String,
    val body: String,
    val timestampMillis: Long,
    val subscriptionId: Int?,
)

/** Входящее SMS, сохранённое в inbox провайдера. */
data class SavedIncomingSms(
    val threadId: Long,
    val address: String,
    val body: String,
    /** SIM, на которую пришло сообщение: автоответ уходит с неё же. */
    val subscriptionId: Int? = null,
)
