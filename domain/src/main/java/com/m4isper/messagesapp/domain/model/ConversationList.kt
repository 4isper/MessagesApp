package com.m4isper.messagesapp.domain.model

/**
 * Диалоги, разложенные по разделам: обычные, архив, спам, заблокированные номера
 * и закрытые замком. Внутри каждого раздела порядок провайдера сохраняется (новые сверху).
 */
data class ConversationList(
    val active: List<ConversationSummary> = emptyList(),
    val archived: List<ConversationSummary> = emptyList(),
    val blocked: List<ConversationSummary> = emptyList(),
    val spam: List<ConversationSummary> = emptyList(),
    /** Диалоги под замком: в остальных разделах они не показываются. */
    val locked: List<ConversationSummary> = emptyList(),
    /** Отложенные диалоги: скрыты до срока, в остальных разделах не показываются. */
    val snoozed: List<ConversationSummary> = emptyList(),
)
