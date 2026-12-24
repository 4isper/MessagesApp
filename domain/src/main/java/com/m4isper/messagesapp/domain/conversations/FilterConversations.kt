package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationSummary

/**
 * Фильтрует диалоги по строке поиска с поддержкой операторов `от:`, `непрочитанные`,
 * `избранные`, `папка:`, `после:`, `до:`. Папки и избранные ветки передаются
 * контекстом [folders] и [starredThreadIds].
 */
fun filterConversations(
    conversations: List<ConversationSummary>,
    query: String,
    folders: ChatFolders = ChatFolders(),
    starredThreadIds: Set<Long> = emptySet(),
): List<ConversationSummary> {
    val parsed = parseSearchQuery(query)
    if (parsed.isEmpty) return conversations
    return conversations.filter { conversation -> parsed.matchesConversation(conversation, folders, starredThreadIds) }
}

/**
 * Подходит ли диалог под разобранный запрос. Вложения и фото в списке диалогов
 * не проверяются, поэтому операторы `есть:вложение`/`есть:фото` исключают строки
 * диалогов — их находят только совпадения по сообщениям. Папка и избранное
 * сверяются с [folders] и [starredThreadIds].
 */
fun SearchQuery.matchesConversation(
    conversation: ConversationSummary,
    folders: ChatFolders = ChatFolders(),
    starredThreadIds: Set<Long> = emptySet(),
): Boolean {
    if (hasAttachment || hasPhoto) return false
    return textMatches(conversation) &&
        fromMatches(conversation) &&
        flagsMatch(conversation, starredThreadIds) &&
        folderMatches(conversation, folders)
}

private fun SearchQuery.flagsMatch(
    conversation: ConversationSummary,
    starredThreadIds: Set<Long>,
): Boolean =
    (!unreadOnly || conversation.hasUnread) &&
        (!isStarred || conversation.threadId in starredThreadIds) &&
        (afterMillis == null || conversation.dateMillis >= afterMillis) &&
        (beforeMillis == null || conversation.dateMillis < beforeMillis)

/** id веток в папке из оператора `папка:`; `null` — оператор не задан. */
fun SearchQuery.folderThreadIds(folders: ChatFolders): Set<Long>? {
    val name = folder?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val ids =
        folders.folders
            .filter { it.name.equals(name, ignoreCase = true) }
            .map { it.id }
            .toSet()
    return folders.assignments.filterValues { it in ids }.keys
}

private fun SearchQuery.folderMatches(
    conversation: ConversationSummary,
    folders: ChatFolders,
): Boolean {
    val threadIds = folderThreadIds(folders) ?: return true
    return conversation.threadId in threadIds
}

private fun SearchQuery.textMatches(conversation: ConversationSummary): Boolean {
    val needle = text.trim()
    if (needle.isEmpty()) return true
    val inParticipants =
        conversation.participants.any { participant ->
            participant.label.contains(needle, ignoreCase = true) ||
                participant.address.contains(needle, ignoreCase = true)
        }
    return conversation.title.contains(needle, ignoreCase = true) ||
        conversation.snippet.contains(needle, ignoreCase = true) ||
        inParticipants
}

private fun SearchQuery.fromMatches(conversation: ConversationSummary): Boolean {
    val sender = from
    if (sender.isNullOrBlank()) return true
    return conversation.participants.any { participant ->
        participant.label.contains(sender, ignoreCase = true) ||
            participant.address.contains(sender, ignoreCase = true)
    }
}
