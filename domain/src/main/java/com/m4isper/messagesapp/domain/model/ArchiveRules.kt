package com.m4isper.messagesapp.domain.model

/** Локальные правила тихой архивации входящих: слова в тексте и маски номеров. */
data class ArchiveRules(
    val keywords: Set<String> = emptySet(),
    val patterns: Set<String> = emptySet(),
) {
    val isEmpty: Boolean
        get() = keywords.isEmpty() && patterns.isEmpty()
}
