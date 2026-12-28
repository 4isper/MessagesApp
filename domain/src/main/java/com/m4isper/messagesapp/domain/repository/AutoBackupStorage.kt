package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.AutoBackupSnapshot

/** Запись автокопии в выбранную пользователем папку SAF с ротацией старых копий. */
interface AutoBackupStorage {
    /** Сохраняет [content] как [fileName] в папке [folderUri]; false — папка недоступна или запись не удалась. */
    suspend fun save(
        folderUri: String,
        fileName: String,
        content: String,
    ): Boolean

    /** Самая свежая автокопия из папки [folderUri] по имени файла; null — копий нет или нет доступа. */
    suspend fun readLatest(folderUri: String): AutoBackupSnapshot?

    /** Конкретная автокопия [fileName] из папки [folderUri]; null — файла нет или нет доступа. */
    suspend fun read(
        folderUri: String,
        fileName: String,
    ): AutoBackupSnapshot? = null
}
