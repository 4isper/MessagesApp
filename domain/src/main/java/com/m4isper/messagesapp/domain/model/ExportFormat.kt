package com.m4isper.messagesapp.domain.model

/** Формат файла на экране экспорта: бэкап приложения, XML SMS Backup & Restore или читаемый текст. */
enum class ExportFormat {
    JSON,
    SMS_BACKUP_XML,
    TEXT,
    HTML,
}
