package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.SimInfo

/** Источник списка активных SIM-карт устройства. */
interface SimRepository {
    /** Активные подписки; пустой список, если телефонии нет или не выдан доступ. */
    suspend fun activeSims(): List<SimInfo>

    /** Системная SIM для SMS; null, если не выдано разрешение или подписка не выбрана. */
    suspend fun defaultSmsSimId(): Int?
}
