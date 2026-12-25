package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.AutoReply
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.model.isAutoReplyActive
import com.m4isper.messagesapp.domain.repository.AutoReplyHistory
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.AutoReplyUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AutoReplyTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val now = ZonedDateTime.of(2026, 12, 24, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

    private class FakeSettings : SettingsStore {
        val state = MutableStateFlow(AppSettings())

        override fun observeSettings(): Flow<AppSettings> = state

        override suspend fun setThemeMode(mode: com.m4isper.messagesapp.domain.model.ThemeMode) = Unit

        override suspend fun setDynamicColor(enabled: Boolean) = Unit

        override suspend fun setAmoledBlack(enabled: Boolean) = Unit

        override suspend fun setAccentColor(color: AccentColor) = Unit

        override suspend fun setNotificationsEnabled(enabled: Boolean) = Unit

        override suspend fun setDefaultSimId(subscriptionId: Int?) = Unit

        override suspend fun setAppLanguage(language: String) = Unit

        override suspend fun setSwipeStartAction(action: com.m4isper.messagesapp.domain.model.SwipeAction) = Unit

        override suspend fun setSwipeEndAction(action: com.m4isper.messagesapp.domain.model.SwipeAction) = Unit

        override suspend fun setUnreadReminderMinutes(minutes: Int) = Unit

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

        override suspend fun setAutoBackupLastFailedAtMillis(millis: Long) = Unit

        override suspend fun setAutoBackupLastBytes(bytes: Long) = Unit

        override suspend fun setMmsQuality(quality: com.m4isper.messagesapp.domain.model.MmsQuality) = Unit

        override suspend fun setAutoCompressOldMmsPhotos(enabled: Boolean) = Unit

        override suspend fun setAutoReplyEnabled(enabled: Boolean) {
            state.value = state.value.copy(autoReplyEnabled = enabled)
        }

        override suspend fun setAutoRetryFailed(enabled: Boolean) = Unit

        override suspend fun setAutoReplyText(text: String) {
            state.value = state.value.copy(autoReplyText = text)
        }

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
    }

    private class FakeHistory : AutoReplyHistory {
        val entries = mutableListOf<Pair<String, Long>>()

        override suspend fun lastReplyAt(address: String): Long =
            entries.filter { it.first == address }.maxOfOrNull { it.second } ?: 0L

        override suspend fun countSince(sinceMillis: Long): Int = entries.count { it.second >= sinceMillis }

        override suspend fun record(
            address: String,
            atMillis: Long,
        ) {
            entries += address to atMillis
        }
    }

    private class FakeFlags : ConversationFlagsStore {
        val state = MutableStateFlow(ConversationFlags())

        override fun observeFlags(): Flow<ConversationFlags> = state

        override suspend fun setPinned(
            threadId: Long,
            pinned: Boolean,
        ) = Unit

        override suspend fun setMuted(
            threadId: Long,
            muted: Boolean,
        ) = Unit

        override suspend fun muteUntil(
            threadId: Long,
            untilMillis: Long,
        ) = Unit

        override suspend fun setSoundUri(
            threadId: Long,
            uri: String?,
        ) = Unit

        override suspend fun setVibration(
            threadId: Long,
            enabled: Boolean,
        ) = Unit

        override suspend fun setLocked(
            threadId: Long,
            locked: Boolean,
        ) = Unit

        override suspend fun clearLocked() = Unit

        override suspend fun snoozeUntil(
            threadId: Long,
            untilMillis: Long,
        ) = Unit

        override suspend fun clearSnooze(threadId: Long) = Unit

        override suspend fun setAutoReply(
            threadId: Long,
            enabled: Boolean,
        ) {
            state.value =
                state.value.copy(
                    autoReplyOffThreadIds =
                        if (enabled) {
                            state.value.autoReplyOffThreadIds - threadId
                        } else {
                            state.value.autoReplyOffThreadIds + threadId
                        },
                )
        }

        override suspend fun setHidePreview(
            threadId: Long,
            hidden: Boolean,
        ) = Unit

        override suspend fun setAutoReplyText(
            threadId: Long,
            text: String?,
        ) = Unit

        override suspend fun prune(existingThreadIds: Set<Long>) = Unit
    }

    private class FakeSender : MessageSender {
        val sent = mutableListOf<Triple<Long?, String, String>>()
        val subscriptionIds = mutableListOf<Int?>()
        var result: SendMessageResult = SendMessageResult.Queued(7L)

        override suspend fun send(
            threadId: Long?,
            address: String,
            body: String,
            subscriptionId: Int?,
        ): SendMessageResult {
            sent += Triple(threadId, address, body)
            subscriptionIds += subscriptionId
            return result
        }

        override suspend fun resend(
            message: Message,
            subscriptionId: Int?,
        ): SendMessageResult = result
    }

    private fun settings(
        enabled: Boolean = true,
        text: String = "Я за рулём, отвечу позже",
        start: Int = 0,
        end: Int = 0,
    ) = AppSettings(
        autoReplyEnabled = enabled,
        autoReplyText = text,
        autoReplyStartMinutes = start,
        autoReplyEndMinutes = end,
    )

    @Test
    fun `window is all day when bounds match and supports day and overnight ranges`() {
        assertTrue(AutoReply.isWindowActive(0, 0, now, zone))
        assertTrue(AutoReply.isWindowActive(9 * 60, 18 * 60, now, zone))
        assertFalse(AutoReply.isWindowActive(13 * 60, 18 * 60, now, zone))
        assertTrue(AutoReply.isWindowActive(22 * 60, 8 * 60, now - 12 * 3_600_000L, zone))
        assertTrue(settings().isAutoReplyActive(now, zone))
        assertTrue(settings(text = "  ").isAutoReplyActive(now, zone))
        assertFalse(settings(enabled = false).isAutoReplyActive(now, zone))
    }

    @Test
    fun `use case replies once per sender per six hours and skips service and loop messages`() =
        runTest {
            val store = FakeSettings().apply { state.value = settings() }
            val history = FakeHistory()
            val sender = FakeSender()
            val flags = FakeFlags()
            var clock = now
            val useCase = AutoReplyUseCase(store, history, sender, flags, { clock }, { zone })

            assertTrue(useCase(7L, "+79990001122", "Привет"))
            assertEquals(listOf(Triple(7L, "+79990001122", "Я за рулём, отвечу позже")), sender.sent)
            assertEquals(1, history.entries.size)

            clock += 60_000L
            assertFalse(useCase(7L, "+79990001122", "Ты где?"))
            assertEquals(1, sender.sent.size)

            clock += AutoReply.MIN_INTERVAL_MILLIS
            assertTrue(useCase(7L, "+79990001122", "Ответь"))
            assertEquals(2, sender.sent.size)

            assertFalse(useCase(null, "900", "Код 1234"))
            assertFalse(useCase(null, "OZON", "Заказ доставлен"))
            assertFalse(useCase(null, "+79990003344", "Я за рулём, отвечу позже"))
            assertEquals(2, sender.sent.size)
        }

    @Test
    fun `daily limit and rejected send are respected`() =
        runTest {
            val store = FakeSettings().apply { state.value = settings() }
            val history = FakeHistory()
            repeat(AutoReply.DAILY_LIMIT) { index -> history.record("+7999$index", now) }
            val sender = FakeSender()
            val flags = FakeFlags()
            val useCase = AutoReplyUseCase(store, history, sender, flags, { now }, { zone })

            assertFalse(useCase(null, "+79990001122", "Привет"))
            assertTrue(sender.sent.isEmpty())

            val emptyHistory = FakeHistory()
            sender.result = SendMessageResult.Rejected(com.m4isper.messagesapp.domain.model.SendFailureReason.FAILED)
            val rejected = AutoReplyUseCase(store, emptyHistory, sender, flags, { now }, { zone })
            assertFalse(rejected(null, "+79990001122", "Привет"))
            assertTrue(emptyHistory.entries.isEmpty())
        }

    @Test
    fun `blank global text skips auto-reply while a chat-specific text still replies`() =
        runTest {
            val store = FakeSettings().apply { state.value = settings(text = "") }
            val history = FakeHistory()
            val sender = FakeSender()
            val flags = FakeFlags()
            val useCase = AutoReplyUseCase(store, history, sender, flags, { now }, { zone })

            assertFalse(useCase(7L, "+79990001122", "Привет"))
            assertTrue(sender.sent.isEmpty())

            flags.state.value = ConversationFlags(autoReplyTexts = mapOf(7L to "Я на встрече"))
            assertTrue(useCase(7L, "+79990001122", "Привет"))
            assertEquals("Я на встрече", sender.sent.single().third)
            assertFalse(useCase(8L, "+79990005566", "Привет"))
            assertEquals(1, sender.sent.size)
        }

    @Test
    fun `contacts only skips unknown senders unless they are known contacts`() =
        runTest {
            val store = FakeSettings().apply { state.value = settings().copy(autoReplyContactsOnly = true) }
            val history = FakeHistory()
            val sender = FakeSender()
            val flags = FakeFlags()
            val useCase = AutoReplyUseCase(store, history, sender, flags, { now }, { zone })

            assertFalse(useCase(7L, "+79990001122", "Привет"))
            assertFalse(useCase(7L, "+79990001122", "Привет", knownContact = false))
            assertTrue(sender.sent.isEmpty())

            assertTrue(useCase(7L, "+79990001122", "Привет", knownContact = true))
            assertEquals(1, sender.sent.size)

            store.state.value = settings().copy(autoReplyContactsOnly = false)
            assertTrue(useCase(8L, "+79990003344", "Привет", knownContact = false))
            assertEquals(2, sender.sent.size)
        }

    @Test
    fun `reply goes via the incoming SIM and per-chat switch disables it`() =
        runTest {
            val store = FakeSettings().apply { state.value = settings() }
            val history = FakeHistory()
            val sender = FakeSender()
            val flags = FakeFlags()
            val useCase = AutoReplyUseCase(store, history, sender, flags, { now }, { zone })

            assertTrue(useCase(7L, "+79990001122", "Привет", subscriptionId = 2))
            assertEquals(listOf<Int?>(2), sender.subscriptionIds)

            flags.state.value = ConversationFlags(autoReplyOffThreadIds = setOf(8L))
            assertFalse(useCase(8L, "+79990005566", "Привет", subscriptionId = 1))
            assertEquals(1, sender.sent.size)
            // Локальный выключатель не задевает другие чаты.
            assertTrue(useCase(9L, "+79990007788", "Привет", subscriptionId = 1))
            assertEquals(listOf<Int?>(2, 1), sender.subscriptionIds)
        }
}
