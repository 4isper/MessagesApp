package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationSummary

/** Оставляет диалоги выбранной пользовательской папки; без папки возвращает список как есть. */
fun filterByFolder(
    conversations: List<ConversationSummary>,
    folders: ChatFolders,
    folderId: String?,
): List<ConversationSummary> =
    if (folderId == null) {
        conversations
    } else {
        conversations.filter { conversation -> folders.assignments[conversation.threadId] == folderId }
    }

/** Непрочитанные по пользовательским папкам: нулевые значения опущены. */
fun folderUnreadCounts(
    conversations: List<ConversationSummary>,
    folders: ChatFolders,
): Map<String, Int> =
    folders.folders
        .mapNotNull { folder ->
            val count =
                conversations.count { conversation ->
                    conversation.hasUnread && folders.assignments[conversation.threadId] == folder.id
                }
            if (count > 0) folder.id to count else null
        }.toMap()
