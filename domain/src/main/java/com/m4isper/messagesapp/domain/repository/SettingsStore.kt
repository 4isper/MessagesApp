package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/**
 * Локальные настройки приложения: тема, цвета обоев, уведомления, SIM
 * по умолчанию, язык и действия свайпа. Наблюдение отдаёт текущее состояние
 * сразу при подписке.
 */
interface SettingsStore {
    fun observeSettings(): Flow<AppSettings>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setDynamicColor(enabled: Boolean)

    suspend fun setNotificationsEnabled(enabled: Boolean)

    suspend fun setDefaultSimId(subscriptionId: Int?)

    /** Пустой тег — язык системы. */
    suspend fun setAppLanguage(language: String)

    suspend fun setSwipeStartAction(action: SwipeAction)

    suspend fun setSwipeEndAction(action: SwipeAction)

    /** Интервал напоминания о непрочитанном в минутах; 0 — выключено. */
    suspend fun setUnreadReminderMinutes(minutes: Int)

    /** Размер текста сообщений в переписке. */
    suspend fun setChatTextSize(size: ChatTextSize)
}
