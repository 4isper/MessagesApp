package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.ParsedBackup

/**
 * Разбирает локальный файл переписки, выбранный пользователем через системный
 * файловый диалог: собственный JSON-экспорт или XML SMS Backup & Restore.
 * Возвращает `null`, если содержимое не похоже ни на один из форматов.
 */
fun parseBackupFile(text: String): ParsedBackup? {
    val trimmed = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
    return when {
        trimmed.startsWith("{") -> readJsonBackup(trimmed)
        trimmed.startsWith("<") -> readSmsBackupXml(trimmed)
        else -> null
    }
}
