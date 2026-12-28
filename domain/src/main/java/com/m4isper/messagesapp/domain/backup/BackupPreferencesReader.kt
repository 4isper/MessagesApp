package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.QuietHours
import com.m4isper.messagesapp.domain.model.Retention
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.model.UnreadReminder

internal fun readBackupPreferences(value: JsonValue?): BackupPreferences? {
    val fields = (value as? JsonValue.Obj)?.fields ?: return null
    val base = BackupPreferences()
    return withRules(fields, withReply(fields, withBehavior(fields, withAppearance(fields, base))))
}

private fun withAppearance(
    fields: Map<String, JsonValue>,
    base: BackupPreferences,
): BackupPreferences =
    base.copy(
        themeMode = enumOr(fields.text("themeMode"), ThemeMode.SYSTEM),
        dynamicColor = fields.flag("dynamicColor") ?: true,
        amoledBlack = fields.flag("amoledBlack") ?: false,
        accentColor = enumOr(fields.text("accentColor"), AccentColor.TEAL),
        chatTextSize = enumOr(fields.text("chatTextSize"), ChatTextSize.NORMAL),
        swipeStartAction = enumOr(fields.text("swipeStartAction"), SwipeAction.DEFAULT_START),
        swipeEndAction = enumOr(fields.text("swipeEndAction"), SwipeAction.DEFAULT_END),
    )

private fun withBehavior(
    fields: Map<String, JsonValue>,
    base: BackupPreferences,
): BackupPreferences =
    base.copy(
        notificationsEnabled = fields.flag("notificationsEnabled") ?: true,
        unreadReminderMinutes = fields.number("unreadReminderMinutes") ?: UnreadReminder.DEFAULT_MINUTES,
        retentionDays = fields.number("retentionDays") ?: Retention.OFF,
        autoDeleteOtp = fields.flag("autoDeleteOtp") ?: false,
        quietHoursEnabled = fields.flag("quietHoursEnabled") ?: false,
        quietHoursStartMinutes = fields.number("quietHoursStartMinutes") ?: QuietHours.DEFAULT_START_MINUTES,
        quietHoursEndMinutes = fields.number("quietHoursEndMinutes") ?: QuietHours.DEFAULT_END_MINUTES,
        quietHoursWeekendEnabled = fields.flag("quietHoursWeekendEnabled") ?: false,
        quietHoursWeekendStartMinutes =
            fields.number("quietHoursWeekendStartMinutes") ?: QuietHours.DEFAULT_WEEKEND_START_MINUTES,
        quietHoursWeekendEndMinutes =
            fields.number("quietHoursWeekendEndMinutes") ?: QuietHours.DEFAULT_WEEKEND_END_MINUTES,
        quietHoursSkipImportant = fields.flag("quietHoursSkipImportant") ?: false,
    )

private fun withReply(
    fields: Map<String, JsonValue>,
    base: BackupPreferences,
): BackupPreferences =
    base.copy(
        mmsQuality = enumOr(fields.text("mmsQuality"), MmsQuality.STANDARD),
        autoCompressOldMmsPhotos = fields.flag("autoCompressOldMmsPhotos") ?: false,
        autoReplyEnabled = fields.flag("autoReplyEnabled") ?: false,
        autoReplyText = fields.text("autoReplyText").orEmpty(),
        autoReplyStartMinutes = fields.number("autoReplyStartMinutes") ?: 0,
        autoReplyEndMinutes = fields.number("autoReplyEndMinutes") ?: 0,
        autoReplyContactsOnly = fields.flag("autoReplyContactsOnly") ?: false,
        autoRetryFailed = fields.flag("autoRetryFailed") ?: true,
    )

private fun withRules(
    fields: Map<String, JsonValue>,
    base: BackupPreferences,
): BackupPreferences {
    val spam = (fields["spamRules"] as? JsonValue.Obj)?.fields.orEmpty()
    val archive = (fields["archiveRules"] as? JsonValue.Obj)?.fields.orEmpty()
    return base.copy(
        templates = templatesOf(fields),
        spamRules =
            SpamRules(
                filterUnknownSenders = spam.flag("filterUnknownSenders") ?: false,
                keywords = spam.stringSet("keywords"),
                patterns = spam.stringSet("patterns"),
            ),
        archiveRules =
            ArchiveRules(
                keywords = archive.stringSet("keywords"),
                patterns = archive.stringSet("patterns"),
            ),
        blockedKeywords = fields.stringSet("blockedKeywords"),
        forwardRules = readForwardRules(fields),
        chatFolders = readChatFolders(fields),
        chatStyles = readChatStyles(fields),
    )
}
