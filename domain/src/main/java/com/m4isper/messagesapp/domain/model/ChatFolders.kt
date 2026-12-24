package com.m4isper.messagesapp.domain.model

/** Пользовательская папка (метка) для локальной группировки диалогов. */
data class ChatFolder(
    val id: String,
    val name: String,
)

/** Локальные папки чатов и назначения веток: threadId → id папки. */
data class ChatFolders(
    val folders: List<ChatFolder> = emptyList(),
    val assignments: Map<Long, String> = emptyMap(),
) {
    fun folderOf(threadId: Long): ChatFolder? =
        assignments[threadId]?.let { folderId -> folders.firstOrNull { folder -> folder.id == folderId } }

    fun threadIdsIn(folderId: String): Set<Long> = assignments.filterValues { assigned -> assigned == folderId }.keys

    companion object {
        const val MAX_NAME_LENGTH = 30
        const val MAX_FOLDERS = 12
    }
}
