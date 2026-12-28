package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/**
 * Локальные настройки приложения: тема, цвета обоев, уведомления, SIM
 * по умолчанию, язык, свайпы, размер текста и срок хранения сообщений.
 * Наблюдение отдаёт текущее состояние сразу при подписке.
 */
@Suppress("TooManyFunctions") // Осознанно: один стор на все локальные настройки.
interface SettingsStore {
    fun observeSettings(): Flow<AppSettings>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setDynamicColor(enabled: Boolean)

    /** Чистый чёрный фон в тёмной теме (AMOLED). */
    suspend fun setAmoledBlack(enabled: Boolean)

    /** Акцентная палитра при выключенных динамических цветах. */
    suspend fun setAccentColor(color: AccentColor)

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

    /** Срок хранения сообщений в днях; 0 — бессрочно. */
    suspend fun setRetentionDays(days: Int)

    /** Автоудаление входящих SMS с кодами подтверждения старше суток. */
    suspend fun setAutoDeleteOtp(enabled: Boolean)

    /** Интервал автобэкапа в днях; 0 — выключен. */
    suspend fun setAutoBackupIntervalDays(days: Int)

    /** Папка SAF для автокопий; пустая строка — папка не выбрана. */
    suspend fun setAutoBackupFolderUri(uri: String)

    /** Время последней удачной автокопии; 0 — копий ещё не было. */
    suspend fun setAutoBackupLastAtMillis(millis: Long)

    /** Пароль шифрования автокопий; пустая строка — шифрование выключено. */
    suspend fun setAutoBackupPassword(password: String)

    /** Включает или выключает тихие часы для входящих уведомлений. */
    suspend fun setQuietHoursEnabled(enabled: Boolean)

    /** Начало тихих часов в минутах от полуночи. */
    suspend fun setQuietHoursStart(minutes: Int)

    /** Окончание тихих часов в минутах от полуночи. */
    suspend fun setQuietHoursEnd(minutes: Int)

    /** Отдельное окно тихих часов на выходных. */
    suspend fun setQuietHoursWeekendEnabled(enabled: Boolean)

    /** Начало выходного окна тихих часов в минутах от полуночи. */
    suspend fun setQuietHoursWeekendStart(minutes: Int)

    /** Окончание выходного окна тихих часов в минутах от полуночи. */
    suspend fun setQuietHoursWeekendEnd(minutes: Int)

    /** Закреплённые и избранные чаты звучат даже в тихие часы. */
    suspend fun setQuietHoursSkipImportant(enabled: Boolean)

    /** Время последней неудачной попытки автобэкапа; 0 — сбросить после успеха. */
    suspend fun setAutoBackupLastFailedAtMillis(millis: Long)

    /** Размер последней удачной автокопии в байтах. */
    suspend fun setAutoBackupLastBytes(bytes: Long)

    /** Пресет сжатия фото для исходящих MMS. */
    suspend fun setMmsQuality(quality: MmsQuality)

    /** Автоматическое ежедневное сжатие фото MMS старше 30 дней. */
    suspend fun setAutoCompressOldMmsPhotos(enabled: Boolean)

    suspend fun setAutoReplyEnabled(enabled: Boolean)

    /** Автоматический повтор отправки упавших SMS и MMS. */
    suspend fun setAutoRetryFailed(enabled: Boolean)

    suspend fun setAutoReplyText(text: String)

    suspend fun setAutoReplyStart(minutes: Int)

    suspend fun setAutoReplyEnd(minutes: Int)

    /** Автоответ только отправителям из контактов. */
    suspend fun setAutoReplyContactsOnly(enabled: Boolean)

    /** Подпись исходящих SMS и MMS. */
    suspend fun setSignatureEnabled(enabled: Boolean)

    suspend fun setSignatureText(text: String)

    /** Звук уведомлений для входящих на SIM; `null` возвращает звук по умолчанию. */
    suspend fun setSimSoundUri(
        subscriptionId: Int,
        uri: String?,
    )

    /** Вибрация уведомлений для входящих на SIM. */
    suspend fun setSimVibration(
        subscriptionId: Int,
        enabled: Boolean,
    )
}
