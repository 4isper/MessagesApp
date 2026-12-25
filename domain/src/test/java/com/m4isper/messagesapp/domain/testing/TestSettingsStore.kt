package com.m4isper.messagesapp.domain.testing

import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.repository.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Настройки в памяти для доменных тестов: сеттеры меняют состояние, чтение отдаёт его сразу. */
class TestSettingsStore(
    initial: AppSettings = AppSettings(),
) : SettingsStore {
    val state = MutableStateFlow(initial)

    override fun observeSettings(): Flow<AppSettings> = state

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.value = state.value.copy(themeMode = mode)
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        state.value = state.value.copy(dynamicColor = enabled)
    }

    override suspend fun setAmoledBlack(enabled: Boolean) {
        state.value = state.value.copy(amoledBlack = enabled)
    }

    override suspend fun setAccentColor(color: AccentColor) {
        state.value = state.value.copy(accentColor = color)
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        state.value = state.value.copy(notificationsEnabled = enabled)
    }

    override suspend fun setDefaultSimId(subscriptionId: Int?) {
        state.value = state.value.copy(defaultSimId = subscriptionId)
    }

    override suspend fun setAppLanguage(language: String) {
        state.value = state.value.copy(appLanguage = language)
    }

    override suspend fun setSwipeStartAction(action: SwipeAction) {
        state.value = state.value.copy(swipeStartAction = action)
    }

    override suspend fun setSwipeEndAction(action: SwipeAction) {
        state.value = state.value.copy(swipeEndAction = action)
    }

    override suspend fun setUnreadReminderMinutes(minutes: Int) {
        state.value = state.value.copy(unreadReminderMinutes = minutes)
    }

    override suspend fun setChatTextSize(size: ChatTextSize) {
        state.value = state.value.copy(chatTextSize = size)
    }

    override suspend fun setRetentionDays(days: Int) {
        state.value = state.value.copy(retentionDays = days)
    }

    override suspend fun setAutoDeleteOtp(enabled: Boolean) {
        state.value = state.value.copy(autoDeleteOtp = enabled)
    }

    override suspend fun setAutoBackupIntervalDays(days: Int) {
        state.value = state.value.copy(autoBackupIntervalDays = days)
    }

    override suspend fun setAutoBackupFolderUri(uri: String) {
        state.value = state.value.copy(autoBackupFolderUri = uri)
    }

    override suspend fun setAutoBackupLastAtMillis(millis: Long) {
        state.value = state.value.copy(autoBackupLastAtMillis = millis)
    }

    override suspend fun setAutoBackupPassword(password: String) {
        state.value = state.value.copy(autoBackupPassword = password)
    }

    override suspend fun setQuietHoursEnabled(enabled: Boolean) {
        state.value = state.value.copy(quietHoursEnabled = enabled)
    }

    override suspend fun setQuietHoursStart(minutes: Int) {
        state.value = state.value.copy(quietHoursStartMinutes = minutes)
    }

    override suspend fun setQuietHoursEnd(minutes: Int) {
        state.value = state.value.copy(quietHoursEndMinutes = minutes)
    }

    override suspend fun setQuietHoursWeekendEnabled(enabled: Boolean) {
        state.value = state.value.copy(quietHoursWeekendEnabled = enabled)
    }

    override suspend fun setQuietHoursWeekendStart(minutes: Int) {
        state.value = state.value.copy(quietHoursWeekendStartMinutes = minutes)
    }

    override suspend fun setQuietHoursWeekendEnd(minutes: Int) {
        state.value = state.value.copy(quietHoursWeekendEndMinutes = minutes)
    }

    override suspend fun setQuietHoursSkipImportant(enabled: Boolean) {
        state.value = state.value.copy(quietHoursSkipImportant = enabled)
    }

    override suspend fun setAutoBackupLastFailedAtMillis(millis: Long) {
        state.value = state.value.copy(autoBackupLastFailedAtMillis = millis)
    }

    override suspend fun setAutoBackupLastBytes(bytes: Long) {
        state.value = state.value.copy(autoBackupLastBytes = bytes)
    }

    override suspend fun setMmsQuality(quality: MmsQuality) {
        state.value = state.value.copy(mmsQuality = quality)
    }

    override suspend fun setAutoCompressOldMmsPhotos(enabled: Boolean) {
        state.value = state.value.copy(autoCompressOldMmsPhotos = enabled)
    }

    override suspend fun setAutoReplyEnabled(enabled: Boolean) {
        state.value = state.value.copy(autoReplyEnabled = enabled)
    }

    override suspend fun setAutoRetryFailed(enabled: Boolean) {
        state.value = state.value.copy(autoRetryFailed = enabled)
    }

    override suspend fun setAutoReplyText(text: String) {
        state.value = state.value.copy(autoReplyText = text)
    }

    override suspend fun setAutoReplyStart(minutes: Int) {
        state.value = state.value.copy(autoReplyStartMinutes = minutes)
    }

    override suspend fun setAutoReplyEnd(minutes: Int) {
        state.value = state.value.copy(autoReplyEndMinutes = minutes)
    }

    override suspend fun setAutoReplyContactsOnly(enabled: Boolean) {
        state.value = state.value.copy(autoReplyContactsOnly = enabled)
    }

    override suspend fun setSignatureEnabled(enabled: Boolean) {
        state.value = state.value.copy(signatureEnabled = enabled)
    }

    override suspend fun setSignatureText(text: String) {
        state.value = state.value.copy(signatureText = text)
    }

    override suspend fun setSimSoundUri(
        subscriptionId: Int,
        uri: String?,
    ) {
        val current = state.value.simSoundUris
        state.value =
            state.value.copy(
                simSoundUris =
                    if (uri == null) current - subscriptionId else current + (subscriptionId to uri.trim()),
            )
    }

    override suspend fun setSimVibration(
        subscriptionId: Int,
        enabled: Boolean,
    ) {
        val current = state.value.simVibrationOff
        state.value =
            state.value.copy(
                simVibrationOff = if (enabled) current - subscriptionId else current + subscriptionId,
            )
    }
}
