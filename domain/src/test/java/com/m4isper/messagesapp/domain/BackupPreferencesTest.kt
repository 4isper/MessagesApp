package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.backup.BackupChatStyle
import com.m4isper.messagesapp.domain.backup.BackupPreferences
import com.m4isper.messagesapp.domain.backup.parseBackupFile
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class BackupPreferencesTest {
    private val preferences =
        BackupPreferences(
            themeMode = ThemeMode.DARK,
            dynamicColor = false,
            amoledBlack = true,
            accentColor = AccentColor.VIOLET,
            notificationsEnabled = false,
            swipeStartAction = SwipeAction.MARK_READ,
            swipeEndAction = SwipeAction.PIN,
            unreadReminderMinutes = 15,
            chatTextSize = ChatTextSize.LARGE,
            retentionDays = 90,
            autoDeleteOtp = true,
            quietHoursEnabled = true,
            quietHoursStartMinutes = 23 * 60,
            quietHoursEndMinutes = 7 * 60,
            quietHoursWeekendEnabled = true,
            quietHoursWeekendStartMinutes = 23 * 60 + 30,
            quietHoursWeekendEndMinutes = 9 * 60,
            quietHoursSkipImportant = true,
            mmsQuality = MmsQuality.HIGH,
            autoCompressOldMmsPhotos = true,
            autoReplyEnabled = true,
            autoReplyText = "Занят \"важно\"\nстрока",
            autoReplyStartMinutes = 9 * 60,
            autoReplyEndMinutes = 18 * 60,
            autoReplyContactsOnly = true,
            autoRetryFailed = false,
            templates =
                listOf(
                    MessageTemplate(id = "t1", text = "Привет, {name}", category = "Друзья"),
                    MessageTemplate(id = "t2", text = "Позвоню позже"),
                ),
            spamRules = SpamRules(filterUnknownSenders = true, keywords = setOf("кредит"), patterns = setOf("900")),
            archiveRules = ArchiveRules(keywords = setOf("акция"), patterns = setOf("+7999*")),
            blockedKeywords = setOf("стоп", "реклама"),
            forwardRules =
                listOf(
                    ForwardRule(
                        id = "r1",
                        sourcePattern = "+7999*",
                        keyword = "код",
                        target = "+79990005555",
                        enabled = false,
                        simChoice = ForwardSimChoice.DEFAULT,
                    ),
                ),
            chatFolders = listOf(ChatFolder("f1", "Семья")),
            chatStyles =
                listOf(
                    BackupChatStyle(
                        address = "+79990001122",
                        title = "Анна «Лето»",
                        note = "Заметка\nстрока",
                        colorIndex = 3,
                        pinned = true,
                        muted = true,
                        soundUri = "content://media/ringtone/1",
                        vibrationOff = true,
                        autoReplyOff = true,
                        autoReplyText = "На связи после 18:00",
                        hidePreview = true,
                        folder = "Семья",
                    ),
                ),
        )

    @Test
    fun `preferences survive a json backup round trip`() {
        val json = buildBackupJson(emptyList(), 1_000L, preferences)

        val parsed = parseBackupFile(json)

        assertNotNull(parsed)
        assertEquals(preferences, parsed?.preferences)
        assertEquals(0, parsed?.messages?.size)
    }

    @Test
    fun `backup without preferences still parses messages and has no preferences`() {
        val legacy =
            "{\"version\":1,\"exportedAtMillis\":1,\"messages\":[" +
                "{\"address\":\"+79990001122\",\"body\":\"Привет\",\"timestampMillis\":5," +
                "\"outgoing\":false,\"read\":true,\"mms\":false}]}"

        val parsed = parseBackupFile(legacy)

        assertNotNull(parsed)
        assertEquals(1, parsed?.messages?.size)
        assertNull(parsed?.preferences)
    }

    @Test
    fun `unknown enum values in preferences fall back to defaults`() {
        val json =
            "{\"version\":1,\"exportedAtMillis\":1,\"messages\":[]," +
                "\"preferences\":{\"themeMode\":\"SEPIA\",\"accentColor\":\"NEON\",\"retentionDays\":999}}"

        val parsed = parseBackupFile(json)

        assertEquals(ThemeMode.SYSTEM, parsed?.preferences?.themeMode)
        assertEquals(AccentColor.TEAL, parsed?.preferences?.accentColor)
        assertEquals(999, parsed?.preferences?.retentionDays)
    }
}
