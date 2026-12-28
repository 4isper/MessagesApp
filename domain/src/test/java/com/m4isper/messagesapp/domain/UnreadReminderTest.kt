package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.UnreadReminder
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.SetUnreadReminderMinutesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UnreadReminderTest {
    private class FakeSettingsStore : SettingsStore {
        val state = MutableStateFlow(AppSettings())

        override fun observeSettings(): Flow<AppSettings> = state

        override suspend fun setThemeMode(mode: com.m4isper.messagesapp.domain.model.ThemeMode) = Unit

        override suspend fun setDynamicColor(enabled: Boolean) = Unit

        override suspend fun setAmoledBlack(enabled: Boolean) = Unit

        override suspend fun setAccentColor(color: com.m4isper.messagesapp.domain.model.AccentColor) = Unit

        override suspend fun setNotificationsEnabled(enabled: Boolean) = Unit

        override suspend fun setDefaultSimId(subscriptionId: Int?) = Unit

        override suspend fun setAppLanguage(language: String) = Unit

        override suspend fun setSwipeStartAction(action: com.m4isper.messagesapp.domain.model.SwipeAction) = Unit

        override suspend fun setSwipeEndAction(action: com.m4isper.messagesapp.domain.model.SwipeAction) = Unit

        override suspend fun setUnreadReminderMinutes(minutes: Int) {
            state.value = state.value.copy(unreadReminderMinutes = minutes)
        }

        override suspend fun setChatTextSize(size: com.m4isper.messagesapp.domain.model.ChatTextSize) = Unit

        override suspend fun setRetentionDays(days: Int) = Unit

        override suspend fun setAutoDeleteOtp(enabled: Boolean) = Unit

        override suspend fun setAutoBackupIntervalDays(days: Int) = Unit

        override suspend fun setAutoBackupFolderUri(uri: String) = Unit

        override suspend fun setAutoBackupLastAtMillis(millis: Long) = Unit

        override suspend fun setAutoBackupPassword(password: String) = Unit

        override suspend fun setQuietHoursEnabled(enabled: Boolean) = Unit

        override suspend fun setQuietHoursStart(minutes: Int) = Unit

        override suspend fun setQuietHoursEnd(minutes: Int) = Unit

        override suspend fun setMmsQuality(quality: MmsQuality) = Unit

        override suspend fun setAutoCompressOldMmsPhotos(enabled: Boolean) = Unit

        override suspend fun setAutoReplyEnabled(enabled: Boolean) = Unit

        override suspend fun setAutoReplyText(text: String) = Unit

        override suspend fun setAutoReplyStart(minutes: Int) = Unit

        override suspend fun setAutoReplyEnd(minutes: Int) = Unit

        override suspend fun setQuietHoursWeekendEnabled(enabled: Boolean) = Unit

        override suspend fun setQuietHoursWeekendStart(minutes: Int) = Unit

        override suspend fun setQuietHoursWeekendEnd(minutes: Int) = Unit

        override suspend fun setQuietHoursSkipImportant(enabled: Boolean) = Unit

        override suspend fun setAutoReplyContactsOnly(enabled: Boolean) = Unit

        override suspend fun setSignatureEnabled(enabled: Boolean) = Unit

        override suspend fun setSignatureText(text: String) = Unit

        override suspend fun setSimSoundUri(
            subscriptionId: Int,
            uri: String?,
        ) = Unit

        override suspend fun setSimVibration(
            subscriptionId: Int,
            enabled: Boolean,
        ) = Unit

        override suspend fun setAutoRetryFailed(enabled: Boolean) = Unit

        override suspend fun setAutoBackupLastFailedAtMillis(millis: Long) = Unit

        override suspend fun setAutoBackupLastBytes(bytes: Long) = Unit
    }

    @Test
    fun `default is five minutes and off is a valid option`() {
        assertEquals(5, AppSettings().unreadReminderMinutes)
        assertEquals(0, UnreadReminder.OFF)
        assertEquals(5, UnreadReminder.normalize(999))
    }

    @Test
    fun `use case saves supported intervals and ignores unknown ones`() =
        runTest {
            val store = FakeSettingsStore()
            val setInterval = SetUnreadReminderMinutesUseCase(store)

            setInterval(15)
            assertEquals(15, store.observeSettings().first().unreadReminderMinutes)

            setInterval(7)
            assertEquals(15, store.observeSettings().first().unreadReminderMinutes)

            setInterval(0)
            assertEquals(0, store.observeSettings().first().unreadReminderMinutes)
        }
}
