package com.m4isper.messagesapp.domain.repository

/** Запись автокопии в выбранную пользователем папку SAF с ротацией старых копий. */
interface AutoBackupStorage {
    /** Сохраняет [content] как [fileName] в папке [folderUri]; false — папка недоступна или запись не удалась. */
    suspend fun save(
        folderUri: String,
        fileName: String,
        content: String,
    ): Boolean
}
