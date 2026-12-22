package com.m4isper.messagesapp.data.mms

import android.content.Context
import java.io.File
import java.io.IOException

/** Authority FileProvider для обмена PDU-файлами с телефонным процессом. */
internal const val MMS_FILE_PROVIDER_SUFFIX = "mmsfiles"

/** Временный файл под скачиваемый PDU: лежит в files/mms и отдаётся телефонному процессу через FileProvider. */
internal fun mmsFileFor(
    context: Context,
    id: String,
): File = File(File(context.filesDir, MMS_DIR), "incoming_$id.pdu")

/** Файл с собранным M-Retrieve/SendReq PDU для отправки через системный MmsService. */
internal fun mmsOutgoingFileFor(
    context: Context,
    id: String,
): File = File(File(context.filesDir, MMS_DIR), "outgoing_$id.pdu")

internal fun deleteMmsFile(path: String): Boolean = runCatching { File(path).delete() }.getOrDefault(false)

internal fun writeMmsPduFile(
    file: File,
    pdu: ByteArray,
): Boolean =
    runCatching {
        file.parentFile?.mkdirs()
        file.writeBytes(pdu)
    }.isSuccess

internal fun prepareMmsFile(file: File) {
    file.parentFile?.mkdirs()
    if (file.exists()) {
        file.writeBytes(ByteArray(0))
    } else if (!file.createNewFile()) {
        throw IOException("Cannot create ${file.name}")
    }
}

internal fun readMmsPdu(path: String): ByteArray? {
    val file = File(path)
    val usable = file.exists() && file.length() in 1..MAX_PDU_BYTES
    return if (usable) runCatching { file.readBytes() }.getOrNull() else null
}

internal fun isMmsRequestExpired(expiresAtMillis: Long?): Boolean =
    expiresAtMillis?.let { expires -> expires <= System.currentTimeMillis() } ?: false

private const val MMS_DIR = "mms"
private const val MAX_PDU_BYTES = 8 * 1024 * 1024
