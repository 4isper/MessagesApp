package com.m4isper.messagesapp.domain.model

/** Активная SIM-карта устройства: id подписки и человекочитаемые названия. */
data class SimInfo(
    val subscriptionId: Int,
    val displayName: String = "",
    val carrierName: String = "",
) {
    /** Что показать в списке выбора: имя SIM от системы, иначе оператор. */
    val label: String
        get() = displayName.ifBlank { carrierName }
}
