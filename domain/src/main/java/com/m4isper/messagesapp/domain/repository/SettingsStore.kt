package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/**
 * Локальные настройки приложения: тема, цвета обоев, уведомления и SIM
 * по умолчанию. Наблюдение отдаёт текущее состояние сразу при подписке.
 */
interface SettingsStore {
    fun observeSettings(): Flow<AppSettings>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setDynamicColor(enabled: Boolean)

    suspend fun setNotificationsEnabled(enabled: Boolean)

    suspend fun setDefaultSimId(subscriptionId: Int?)
}
