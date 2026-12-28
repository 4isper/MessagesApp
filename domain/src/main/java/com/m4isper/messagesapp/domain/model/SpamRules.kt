package com.m4isper.messagesapp.domain.model

/**
 * Локальные правила папки «Спам»: неизвестные отправители, ключевые слова
 * и маски номеров. Применяются к новым входящим SMS без обращения к сети.
 */
data class SpamRules(
    /** Номера, которых нет в контактах, сразу попадают в спам. */
    val filterUnknownSenders: Boolean = false,
    /** Слова и фразы в тексте: без учёта регистра. */
    val keywords: Set<String> = emptySet(),
    /** Маски номеров из цифр и `*`: «900» — точный номер, «+7999*» — префикс. */
    val patterns: Set<String> = emptySet(),
)
