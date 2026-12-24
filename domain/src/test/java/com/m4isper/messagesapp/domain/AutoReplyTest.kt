package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.AutoReply
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.model.isAutoReplyActive
import com.m4isper.messagesapp.domain.repository.AutoReplyHistory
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

        override suspend fun setAutoReplyEnabled(enabled: Boolean) {
            state.value = state.value.copy(autoReplyEnabled = enabled)
        }

        override suspend fun setAutoReplyText(text: String) {
            state.value = state.value.copy(autoReplyText = text)
        }

        override suspend fun setAutoReplyStart(minutes: Int) = Unit

        override suspend fun setAutoReplyEnd(minutes: Int) = Unit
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

    private class FakeSender : MessageSender {
        val sent = mutableListOf<Triple<Long?, String, String>>()
        var result: SendMessageResult = SendMessageResult.Queued(7L)

        override suspend fun send(
            threadId: Long?,
            address: String,
            body: String,
            subscriptionId: Int?,
        ): SendMessageResult {
            sent += Triple(threadId, address, body)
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
        assertFalse(settings(text = "  ").isAutoReplyActive(now, zone))
        assertFalse(settings(enabled = false).isAutoReplyActive(now, zone))
    }

    @Test
    fun `use case replies once per sender per six hours and skips service and loop messages`() =
        runTest {
            val store = FakeSettings().apply { state.value = settings() }
            val history = FakeHistory()
            val sender = FakeSender()
            var clock = now
            val useCase = AutoReplyUseCase(store, history, sender, { clock }, { zone })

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
            val useCase = AutoReplyUseCase(store, history, sender, { now }, { zone })

            assertFalse(useCase(null, "+79990001122", "Привет"))
            assertTrue(sender.sent.isEmpty())

            val emptyHistory = FakeHistory()
            sender.result = SendMessageResult.Rejected(com.m4isper.messagesapp.domain.model.SendFailureReason.FAILED)
            val rejected = AutoReplyUseCase(store, emptyHistory, sender, { now }, { zone })
            assertFalse(rejected(null, "+79990001122", "Привет"))
            assertTrue(emptyHistory.entries.isEmpty())
        }
}
