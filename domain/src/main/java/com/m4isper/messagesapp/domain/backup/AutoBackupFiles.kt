package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.AutoBackup
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
private val FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

/** Имя файла автокопии: метка времени сортируется лексикографически как время. */
fun autoBackupFileName(
    timestampMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): String =
    AutoBackup.FILE_PREFIX +
        FILE_STAMP.format(Instant.ofEpochMilli(timestampMillis).atZone(zone)) +
        AutoBackup.FILE_SUFFIX

/** Имена автокопий старше последних [keep]: их удаляем при ротации. Чужие файлы не трогаем. */
fun staleAutoBackupFiles(
    fileNames: List<String>,
    keep: Int = AutoBackup.KEEP_FILES,
): List<String> = fileNames.filter(::isAutoBackupFile).sorted().dropLast(keep.coerceAtLeast(0))

/** Имя самой свежей автокопии в папке (метка времени сортируется лексикографически); null — копий нет. */
fun latestAutoBackupFile(fileNames: List<String>): String? = fileNames.filter(::isAutoBackupFile).maxOrNull()

private fun isAutoBackupFile(name: String): Boolean =
    name.startsWith(AutoBackup.FILE_PREFIX) && name.endsWith(AutoBackup.FILE_SUFFIX)

/** Пора ли делать копию: интервал включён, копий ещё не было или прошёл срок. */
fun isAutoBackupDue(
    lastBackupAtMillis: Long,
    intervalDays: Int,
    nowMillis: Long,
): Boolean =
    intervalDays > 0 &&
        (lastBackupAtMillis <= 0L || nowMillis - lastBackupAtMillis >= intervalDays * MILLIS_PER_DAY)
