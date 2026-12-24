package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.MessageTemplate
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
    )

private fun withReply(
    fields: Map<String, JsonValue>,
    base: BackupPreferences,
): BackupPreferences =
    base.copy(
        mmsQuality = enumOr(fields.text("mmsQuality"), MmsQuality.STANDARD),
        autoReplyEnabled = fields.flag("autoReplyEnabled") ?: false,
        autoReplyText = fields.text("autoReplyText").orEmpty(),
        autoReplyStartMinutes = fields.number("autoReplyStartMinutes") ?: 0,
        autoReplyEndMinutes = fields.number("autoReplyEndMinutes") ?: 0,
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
    )
}

private fun templatesOf(fields: Map<String, JsonValue>): List<MessageTemplate> {
    val items = (fields["templates"] as? JsonValue.Arr)?.items ?: return emptyList()
    return items.mapNotNull { item ->
        val templateFields = (item as? JsonValue.Obj)?.fields ?: return@mapNotNull null
        val text = templateFields.text("text")?.trim().orEmpty()
        if (text.isEmpty()) return@mapNotNull null
        val id = templateFields.text("id")?.takeIf { it.isNotBlank() } ?: text
        MessageTemplate(id = id, text = text, category = templateFields.text("category").orEmpty())
    }
}

private fun Map<String, JsonValue>.text(key: String): String? = (this[key] as? JsonValue.Str)?.value

private fun Map<String, JsonValue>.flag(key: String): Boolean? = (this[key] as? JsonValue.Bool)?.value

private fun Map<String, JsonValue>.number(key: String): Int? = (this[key] as? JsonValue.Num)?.raw?.toIntOrNull()

private fun Map<String, JsonValue>.stringSet(key: String): Set<String> =
    (this[key] as? JsonValue.Arr)
        ?.items
        .orEmpty()
        .mapNotNull { item -> (item as? JsonValue.Str)?.value?.trim()?.takeIf { it.isNotEmpty() } }
        .toSet()

private inline fun <reified E : Enum<E>> enumOr(
    raw: String?,
    default: E,
): E = enumValues<E>().firstOrNull { it.name == raw } ?: default
