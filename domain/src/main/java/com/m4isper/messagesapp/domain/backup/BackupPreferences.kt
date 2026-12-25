package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.QuietHours
import com.m4isper.messagesapp.domain.model.Retention
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.model.UnreadReminder

/**
 * Настройки приложения, шаблоны ответов и локальные правила (спам, тихая архивация,
 * запрещённые слова), которые переносятся JSON-экспортом и автобэкапом. Пароли,
 * папка автобэкапа, SIM по умолчанию и язык устройства не переносятся.
 */
data class BackupPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val amoledBlack: Boolean = false,
    val accentColor: AccentColor = AccentColor.TEAL,
    val notificationsEnabled: Boolean = true,
    val swipeStartAction: SwipeAction = SwipeAction.DEFAULT_START,
    val swipeEndAction: SwipeAction = SwipeAction.DEFAULT_END,
    val unreadReminderMinutes: Int = UnreadReminder.DEFAULT_MINUTES,
    val chatTextSize: ChatTextSize = ChatTextSize.NORMAL,
    val retentionDays: Int = Retention.OFF,
    val autoDeleteOtp: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartMinutes: Int = QuietHours.DEFAULT_START_MINUTES,
    val quietHoursEndMinutes: Int = QuietHours.DEFAULT_END_MINUTES,
    val quietHoursWeekendEnabled: Boolean = false,
    val quietHoursWeekendStartMinutes: Int = QuietHours.DEFAULT_WEEKEND_START_MINUTES,
    val quietHoursWeekendEndMinutes: Int = QuietHours.DEFAULT_WEEKEND_END_MINUTES,
    val quietHoursSkipImportant: Boolean = false,
    val mmsQuality: MmsQuality = MmsQuality.STANDARD,
    val autoCompressOldMmsPhotos: Boolean = false,
    val autoReplyEnabled: Boolean = false,
    val autoReplyText: String = "",
    val autoReplyStartMinutes: Int = 0,
    val autoReplyEndMinutes: Int = 0,
    val autoReplyContactsOnly: Boolean = false,
    val autoRetryFailed: Boolean = true,
    val templates: List<MessageTemplate> = emptyList(),
    val spamRules: SpamRules = SpamRules(),
    val archiveRules: ArchiveRules = ArchiveRules(),
    val blockedKeywords: Set<String> = emptySet(),
    val forwardRules: List<ForwardRule> = emptyList(),
    val chatFolders: List<ChatFolder> = emptyList(),
    /** Оформление, флаги и папка чатов по адресату: переносятся на ветки с тем же собеседником. */
    val chatStyles: List<BackupChatStyle> = emptyList(),
)

/** Локальное имя, заметка, цвет, безопасные флаги и папка чата, привязанные к адресату. */
data class BackupChatStyle(
    val address: String,
    val title: String = "",
    val note: String = "",
    val colorIndex: Int? = null,
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val soundUri: String = "",
    val vibrationOff: Boolean = false,
    val autoReplyOff: Boolean = false,
    val autoReplyText: String = "",
    val hidePreview: Boolean = false,
    val folder: String = "",
) {
    val hasData: Boolean
        get() =
            title.isNotBlank() ||
                note.isNotBlank() ||
                colorIndex != null ||
                pinned ||
                muted ||
                soundUri.isNotBlank() ||
                vibrationOff ||
                autoReplyOff ||
                autoReplyText.isNotBlank() ||
                hidePreview ||
                folder.isNotBlank()
}

internal fun backupPreferencesJson(preferences: BackupPreferences): String =
    buildString {
        append('{')
        append(appearanceJson(preferences))
        append(behaviorJson(preferences))
        append("\"templates\":[").append(templatesJson(preferences.templates)).append("],")
        append("\"blockedKeywords\":").append(stringSetJson(preferences.blockedKeywords)).append(',')
        append("\"archiveRules\":{\"keywords\":")
            .append(stringSetJson(preferences.archiveRules.keywords))
            .append(",\"patterns\":")
            .append(stringSetJson(preferences.archiveRules.patterns))
            .append("},")
        append("\"spamRules\":{\"filterUnknownSenders\":")
            .append(preferences.spamRules.filterUnknownSenders)
            .append(",\"keywords\":")
            .append(stringSetJson(preferences.spamRules.keywords))
            .append(",\"patterns\":")
            .append(stringSetJson(preferences.spamRules.patterns))
            .append("},")
        append("\"forwardRules\":").append(forwardRulesJson(preferences.forwardRules)).append(',')
        append("\"chatFolders\":").append(foldersJson(preferences.chatFolders)).append(',')
        append("\"chatStyles\":").append(chatStylesJson(preferences.chatStyles))
        append('}')
    }

private fun appearanceJson(preferences: BackupPreferences): String =
    buildString {
        append("\"themeMode\":\"").append(preferences.themeMode.name).append("\",")
        append("\"dynamicColor\":").append(preferences.dynamicColor).append(',')
        append("\"amoledBlack\":").append(preferences.amoledBlack).append(',')
        append("\"accentColor\":\"").append(preferences.accentColor.name).append("\",")
        append("\"notificationsEnabled\":").append(preferences.notificationsEnabled).append(',')
        append("\"swipeStartAction\":\"").append(preferences.swipeStartAction.name).append("\",")
        append("\"swipeEndAction\":\"").append(preferences.swipeEndAction.name).append("\",")
        append("\"unreadReminderMinutes\":").append(preferences.unreadReminderMinutes).append(',')
        append("\"chatTextSize\":\"").append(preferences.chatTextSize.name).append("\",")
        append("\"retentionDays\":").append(preferences.retentionDays).append(',')
        append("\"autoDeleteOtp\":").append(preferences.autoDeleteOtp).append(',')
    }

private fun behaviorJson(preferences: BackupPreferences): String =
    buildString {
        append("\"quietHoursEnabled\":").append(preferences.quietHoursEnabled).append(',')
        append("\"quietHoursStartMinutes\":").append(preferences.quietHoursStartMinutes).append(',')
        append("\"quietHoursEndMinutes\":").append(preferences.quietHoursEndMinutes).append(',')
        append("\"quietHoursWeekendEnabled\":").append(preferences.quietHoursWeekendEnabled).append(',')
        append("\"quietHoursWeekendStartMinutes\":").append(preferences.quietHoursWeekendStartMinutes).append(',')
        append("\"quietHoursWeekendEndMinutes\":").append(preferences.quietHoursWeekendEndMinutes).append(',')
        append("\"quietHoursSkipImportant\":").append(preferences.quietHoursSkipImportant).append(',')
        append("\"mmsQuality\":\"").append(preferences.mmsQuality.name).append("\",")
        append("\"autoCompressOldMmsPhotos\":").append(preferences.autoCompressOldMmsPhotos).append(',')
        append("\"autoReplyEnabled\":").append(preferences.autoReplyEnabled).append(',')
        append("\"autoReplyText\":\"").append(preferences.autoReplyText.backupJsonEscaped()).append("\",")
        append("\"autoReplyStartMinutes\":").append(preferences.autoReplyStartMinutes).append(',')
        append("\"autoReplyEndMinutes\":").append(preferences.autoReplyEndMinutes).append(',')
        append("\"autoReplyContactsOnly\":").append(preferences.autoReplyContactsOnly).append(',')
        append("\"autoRetryFailed\":").append(preferences.autoRetryFailed).append(',')
    }

private fun forwardRulesJson(rules: List<ForwardRule>): String =
    rules.joinToString(separator = ",", prefix = "[", postfix = "]") { rule ->
        "{\"id\":\"${rule.id.backupJsonEscaped()}\"," +
            "\"sourcePattern\":\"${rule.sourcePattern.backupJsonEscaped()}\"," +
            "\"keyword\":\"${rule.keyword.backupJsonEscaped()}\"," +
            "\"target\":\"${rule.target.backupJsonEscaped()}\"," +
            "\"enabled\":${rule.enabled}," +
            "\"simChoice\":\"${rule.simChoice.name}\"}"
    }

private fun foldersJson(folders: List<ChatFolder>): String =
    folders.joinToString(separator = ",", prefix = "[", postfix = "]") { folder ->
        "{\"id\":\"${folder.id.backupJsonEscaped()}\",\"name\":\"${folder.name.backupJsonEscaped()}\"}"
    }

private fun chatStylesJson(styles: List<BackupChatStyle>): String =
    styles.joinToString(separator = ",", prefix = "[", postfix = "]") { style ->
        "{\"address\":\"${style.address.backupJsonEscaped()}\"," +
            "\"title\":\"${style.title.backupJsonEscaped()}\"," +
            "\"note\":\"${style.note.backupJsonEscaped()}\"," +
            (style.colorIndex?.let { "\"colorIndex\":$it," } ?: "") +
            "\"pinned\":${style.pinned}," +
            "\"muted\":${style.muted}," +
            "\"soundUri\":\"${style.soundUri.backupJsonEscaped()}\"," +
            "\"vibrationOff\":${style.vibrationOff}," +
            "\"autoReplyOff\":${style.autoReplyOff}," +
            "\"autoReplyText\":\"${style.autoReplyText.backupJsonEscaped()}\"," +
            "\"hidePreview\":${style.hidePreview}," +
            "\"folder\":\"${style.folder.backupJsonEscaped()}\"}"
    }

private fun templatesJson(templates: List<MessageTemplate>): String =
    templates.joinToString(separator = ",") { template ->
        "{\"id\":\"${template.id.backupJsonEscaped()}\"," +
            "\"text\":\"${template.text.backupJsonEscaped()}\"," +
            "\"category\":\"${template.category.backupJsonEscaped()}\"}"
    }

private fun stringSetJson(values: Set<String>): String =
    values.joinToString(separator = ",", prefix = "[", postfix = "]") { value -> "\"${value.backupJsonEscaped()}\"" }

internal fun String.backupJsonEscaped(): String =
    buildString {
        for (ch in this@backupJsonEscaped) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }
