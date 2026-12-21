package com.m4isper.messagesapp.domain.model

/**
 * Диалоги, разложенные по разделам: обычные, архив, спам и заблокированные номера.
 * Внутри каждого раздела порядок провайдера сохраняется (новые сверху).
 */
data class ConversationList(
    val active: List<ConversationSummary> = emptyList(),
    val archived: List<ConversationSummary> = emptyList(),
    val blocked: List<ConversationSummary> = emptyList(),
    val spam: List<ConversationSummary> = emptyList(),
)
