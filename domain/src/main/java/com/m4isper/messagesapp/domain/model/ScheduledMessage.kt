package com.m4isper.messagesapp.domain.model

/** Отложенное SMS: уйдёт получателю в [sendAtMillis], пока жив будильник. */
data class ScheduledMessage(
    val id: String,
    val address: String,
    val body: String,
    val sendAtMillis: Long,
    val subscriptionId: Int? = null,
    val threadId: Long? = null,
    /** Повтор после успешной отправки: дни рождения, напоминания и т. п. */
    val repeat: RepeatRule = RepeatRule.NONE,
)
