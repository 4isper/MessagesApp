package com.m4isper.messagesapp.domain.model

/** Шаблон быстрого ответа: текст с переменной `{name}` и необязательная категория. */
data class MessageTemplate(
    val id: String,
    val text: String,
    val category: String = "",
)
