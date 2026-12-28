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

/**
 * Итоговая SIM для отправки: выбор диалога, иначе SIM по умолчанию из настроек,
 * иначе системная SIM (`null`). Неактивные карты пропускаются на каждом шаге.
 */
fun resolveEffectiveSim(
    threadChoice: Int?,
    appDefault: Int?,
    sims: List<SimInfo>,
): Int? = resolveSimChoice(threadChoice, sims) ?: resolveSimChoice(appDefault, sims)

/**
 * SIM по умолчанию для подписи: выбор в настройках приложения, иначе системная
 * SIM для SMS. Нужна только для отображения, пока выбор не сделан явно.
 */
fun resolveDefaultSim(
    appDefault: Int?,
    systemDefault: Int?,
    sims: List<SimInfo>,
): Int? = resolveSimChoice(appDefault, sims) ?: resolveSimChoice(systemDefault, sims)
