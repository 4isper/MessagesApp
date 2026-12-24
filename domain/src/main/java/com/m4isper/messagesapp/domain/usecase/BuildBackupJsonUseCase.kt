package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.BackupPreferences
import com.m4isper.messagesapp.domain.backup.backupPreferencesJson
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.repository.ConversationRepository

/** Собирает локальный JSON-бэкап SMS и MMS (вложения в base64); файл пользователь сохраняет сам через SAF. */
class BuildBackupJsonUseCase(
    private val repository: ConversationRepository,
    private val collectPreferences: CollectBackupPreferencesUseCase? = null,
) {
    suspend operator fun invoke(threadIds: Set<Long>? = null): String {
        val messages = repository.loadMessagesForBackup(threadIds)
        return buildBackupJson(messages, System.currentTimeMillis(), collectPreferences?.invoke())
    }

    /** JSON только с настройками, правилами, папками и оформлением чатов, без сообщений. */
    suspend fun buildPreferencesOnly(): String =
        buildBackupJson(emptyList(), System.currentTimeMillis(), collectPreferences?.invoke())
}

fun buildBackupJson(
    messages: List<BackupMessage>,
    exportedAtMillis: Long,
    preferences: BackupPreferences? = null,
): String {
    val items =
        messages.joinToString(separator = ",") { message ->
            buildString {
                append("{\"address\":\"").append(message.address.jsonEscaped()).append("\",")
                append("\"body\":\"").append(message.body.jsonEscaped()).append("\",")
                append("\"timestampMillis\":").append(message.timestampMillis).append(",")
                append("\"outgoing\":").append(message.outgoing).append(",")
                append("\"read\":").append(message.read).append(",")
                append("\"mms\":").append(message.isMms)
                if (message.attachments.isNotEmpty()) {
                    append(",\"attachments\":[")
                    append(
                        message.attachments.joinToString(separator = ",") { attachment -> attachmentJson(attachment) },
                    )
                    append("]")
                }
                append("}")
            }
        }
    val preferencesPart = preferences?.let { value -> ",\"preferences\":${backupPreferencesJson(value)}" }.orEmpty()
    return "{\"version\":1,\"exportedAtMillis\":$exportedAtMillis,\"messages\":[$items]$preferencesPart}"
}

private fun attachmentJson(attachment: BackupAttachment): String =
    buildString {
        append("{\"contentType\":\"").append(attachment.contentType.jsonEscaped()).append("\",")
        append("\"name\":\"").append(attachment.fileName.jsonEscaped()).append("\"")
        if (attachment.dataBase64 != null) {
            append(",\"data\":\"").append(attachment.dataBase64.jsonEscaped()).append("\"")
        }
        append("}")
    }

private fun String.jsonEscaped(): String =
    buildString {
        for (ch in this@jsonEscaped) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else ->
                    if (ch.code < JSON_CONTROL_LIMIT) {
                        append("\\u").append(ch.code.toString(JSON_HEX_RADIX).padStart(JSON_UNICODE_DIGITS, '0'))
                    } else {
                        append(ch)
                    }
            }
        }
    }

private const val JSON_CONTROL_LIMIT = 32
private const val JSON_UNICODE_DIGITS = 4
private const val JSON_HEX_RADIX = 16
