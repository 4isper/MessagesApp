package com.m4isper.messagesapp.domain.sim

import com.m4isper.messagesapp.domain.model.SimInfo

/**
 * Приводит сохранённый выбор SIM к текущему набору активных карт: если карту
 * вынули или подписка сменилась, отправка идёт через SIM по умолчанию (`null`).
 */
fun resolveSimChoice(
    chosenSubscriptionId: Int?,
    sims: List<SimInfo>,
): Int? = chosenSubscriptionId?.takeIf { id -> sims.any { it.subscriptionId == id } }
