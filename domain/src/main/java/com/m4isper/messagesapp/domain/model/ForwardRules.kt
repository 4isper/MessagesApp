package com.m4isper.messagesapp.domain.model

/**
 * Правило пересылки входящих на другой номер: срабатывает по маске отправителя
 * и/или слову в тексте; хотя бы одно условие должно быть заполнено.
 */
data class ForwardRule(
    val id: String,
    val sourcePattern: String = "",
    val keyword: String = "",
    val target: String,
)

/** Набор локальных правил пересылки входящих SMS и MMS. */
data class ForwardRules(
    val rules: List<ForwardRule> = emptyList(),
) {
    val isEmpty: Boolean
        get() = rules.isEmpty()
}
