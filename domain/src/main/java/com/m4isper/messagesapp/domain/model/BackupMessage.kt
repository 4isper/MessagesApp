package com.m4isper.messagesapp.domain.model

/** Плоская запись SMS или MMS для локального экспорта в JSON (без сети и облака). */
data class BackupMessage(
    val address: String,
    val body: String,
    val timestampMillis: Long,
    val outgoing: Boolean,
    val read: Boolean,
    val isMms: Boolean = false,
    val attachments: List<BackupAttachment> = emptyList(),
    /** Ветка провайдера, из которой прочитана запись; 0 — ветка неизвестна (например, после импорта). */
    val threadId: Long = 0L,
)
