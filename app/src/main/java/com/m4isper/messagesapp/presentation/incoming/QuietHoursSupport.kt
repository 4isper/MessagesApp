package com.m4isper.messagesapp.presentation.incoming

import com.m4isper.messagesapp.di.AppGraph
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.isQuietAt
import com.m4isper.messagesapp.domain.model.isQuietFor
import kotlinx.coroutines.flow.first

/**
 * Тихие ли часы для [threadId] с учётом исключения для закреплённых и избранных чатов.
 * Избранные ветки читаются только когда исключение включено.
 */
internal suspend fun AppGraph.isQuietForThread(
    threadId: Long,
    settings: AppSettings,
    flags: ConversationFlags,
    nowMillis: Long = System.currentTimeMillis(),
): Boolean {
    if (!settings.quietHoursSkipImportant) return settings.isQuietAt(nowMillis)
    val starred =
        runCatching { observeStarredMessages().first().map { hit -> hit.threadId }.toSet() }
            .getOrDefault(emptySet())
    return settings.isQuietFor(threadId, flags, starred, nowMillis)
}
