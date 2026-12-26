package com.m4isper.messagesapp.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Quickreply
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.presentation.settings.components.SettingsActionRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoiceRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsSections
import com.m4isper.messagesapp.presentation.settings.components.SettingsSwitch
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Содержимое вложенного экрана настроек: тихие часы, автоответ, автобэкап или лицензии. */
@Composable
internal fun SettingsSubScreenContent(
    subScreen: SettingsSubScreen,
    settings: AppSettings,
    viewModel: SettingsViewModel,
    handlers: SettingsSubScreenHandlers,
) {
    when (subScreen) {
        SettingsSubScreen.QUIET_HOURS ->
            SettingsSections(sections = listOf(quietHoursSection(settings, viewModel, handlers)))
        SettingsSubScreen.AUTO_REPLY ->
            SettingsSections(sections = listOf(autoReplySection(settings, viewModel, handlers)))
        SettingsSubScreen.AUTO_BACKUP ->
            SettingsSections(sections = listOf(autoBackupSection(settings, handlers)))
        SettingsSubScreen.LICENSES -> LicensesContent()
    }
}

@Composable
private fun quietHoursSection(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    handlers: SettingsSubScreenHandlers,
): SettingsSectionSpec {
    val enabled = settings.quietHoursEnabled
    val weekendEnabled = enabled && settings.quietHoursWeekendEnabled
    val rows =
        listOf(
            SettingsRowSpec(
                "quiet_hours_enabled",
                stringResource(R.string.settings_quiet_hours_title),
                "settings_quiet_hours",
            ) {
                SettingsSwitch(
                    icon = Icons.Filled.NotificationsOff,
                    label = stringResource(R.string.settings_quiet_hours_title),
                    description = stringResource(R.string.settings_quiet_hours_summary),
                    checked = enabled,
                    onCheckedChange = viewModel::setQuietHoursEnabled,
                    testTag = "settings_quiet_hours",
                )
            },
            SettingsRowSpec(
                "quiet_hours_start",
                stringResource(R.string.settings_quiet_hours_start_title),
                "settings_quiet_hours_start",
                visible = enabled,
            ) {
                SettingsChoiceRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.settings_quiet_hours_start_title),
                    value = formatQuietTime(settings.quietHoursStartMinutes),
                    onClick = { handlers.onQuietHoursTarget(QuietHoursTarget.START) },
                    testTag = "settings_quiet_hours_start",
                )
            },
            SettingsRowSpec(
                "quiet_hours_end",
                stringResource(R.string.settings_quiet_hours_end_title),
                "settings_quiet_hours_end",
                visible = enabled,
            ) {
                SettingsChoiceRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.settings_quiet_hours_end_title),
                    value = formatQuietTime(settings.quietHoursEndMinutes),
                    onClick = { handlers.onQuietHoursTarget(QuietHoursTarget.END) },
                    testTag = "settings_quiet_hours_end",
                )
            },
            SettingsRowSpec(
                "quiet_hours_skip_important",
                stringResource(R.string.settings_quiet_hours_skip_important_title),
                "settings_quiet_hours_skip_important",
                subtitle = stringResource(R.string.settings_quiet_hours_skip_important_summary),
                visible = enabled,
            ) {
                SettingsSwitch(
                    icon = Icons.Filled.PushPin,
                    label = stringResource(R.string.settings_quiet_hours_skip_important_title),
                    description = stringResource(R.string.settings_quiet_hours_skip_important_summary),
                    checked = settings.quietHoursSkipImportant,
                    onCheckedChange = viewModel::setQuietHoursSkipImportant,
                    testTag = "settings_quiet_hours_skip_important",
                )
            },
            SettingsRowSpec(
                "quiet_hours_weekend",
                stringResource(R.string.settings_quiet_hours_weekend_title),
                "settings_quiet_hours_weekend",
                subtitle = stringResource(R.string.settings_quiet_hours_weekend_summary),
                visible = enabled,
            ) {
                SettingsSwitch(
                    icon = Icons.Filled.Schedule,
                    label = stringResource(R.string.settings_quiet_hours_weekend_title),
                    description = stringResource(R.string.settings_quiet_hours_weekend_summary),
                    checked = settings.quietHoursWeekendEnabled,
                    onCheckedChange = viewModel::setQuietHoursWeekendEnabled,
                    testTag = "settings_quiet_hours_weekend",
                )
            },
            SettingsRowSpec(
                "quiet_hours_weekend_start",
                stringResource(R.string.settings_quiet_hours_weekend_start_title),
                "settings_quiet_hours_weekend_start",
                visible = weekendEnabled,
            ) {
                SettingsChoiceRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.settings_quiet_hours_weekend_start_title),
                    value = formatQuietTime(settings.quietHoursWeekendStartMinutes),
                    onClick = { handlers.onQuietHoursTarget(QuietHoursTarget.WEEKEND_START) },
                    testTag = "settings_quiet_hours_weekend_start",
                )
            },
            SettingsRowSpec(
                "quiet_hours_weekend_end",
                stringResource(R.string.settings_quiet_hours_weekend_end_title),
                "settings_quiet_hours_weekend_end",
                visible = weekendEnabled,
            ) {
                SettingsChoiceRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.settings_quiet_hours_weekend_end_title),
                    value = formatQuietTime(settings.quietHoursWeekendEndMinutes),
                    onClick = { handlers.onQuietHoursTarget(QuietHoursTarget.WEEKEND_END) },
                    testTag = "settings_quiet_hours_weekend_end",
                )
            },
        )
    return SettingsSectionSpec("quiet_hours", "", rows)
}

@Composable
private fun autoReplySection(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    handlers: SettingsSubScreenHandlers,
): SettingsSectionSpec {
    val enabled = settings.autoReplyEnabled
    val allDay = settings.autoReplyStartMinutes == settings.autoReplyEndMinutes
    val rows =
        listOf(
            SettingsRowSpec(
                "auto_reply_enabled",
                stringResource(R.string.settings_auto_reply_title),
                "settings_auto_reply",
            ) {
                SettingsSwitch(
                    icon = Icons.Filled.Quickreply,
                    label = stringResource(R.string.settings_auto_reply_title),
                    description = stringResource(R.string.settings_auto_reply_summary),
                    checked = enabled,
                    onCheckedChange = viewModel::setAutoReplyEnabled,
                    testTag = "settings_auto_reply",
                )
            },
            SettingsRowSpec(
                "auto_reply_text",
                stringResource(R.string.settings_auto_reply_text_title),
                "settings_auto_reply_text",
                visible = enabled,
            ) {
                SettingsActionRow(
                    icon = Icons.Filled.Quickreply,
                    title = stringResource(R.string.settings_auto_reply_text_title),
                    subtitle =
                        settings.autoReplyText.ifBlank {
                            stringResource(R.string.settings_auto_reply_text_empty)
                        },
                    onClick = handlers.onAutoReplyTextClick,
                    testTag = "settings_auto_reply_text",
                )
            },
            SettingsRowSpec(
                "auto_reply_contacts_only",
                stringResource(R.string.settings_auto_reply_contacts_only_title),
                "settings_auto_reply_contacts_only",
                subtitle = stringResource(R.string.settings_auto_reply_contacts_only_summary),
                visible = enabled,
            ) {
                SettingsSwitch(
                    icon = Icons.Filled.Person,
                    label = stringResource(R.string.settings_auto_reply_contacts_only_title),
                    description = stringResource(R.string.settings_auto_reply_contacts_only_summary),
                    checked = settings.autoReplyContactsOnly,
                    onCheckedChange = viewModel::setAutoReplyContactsOnly,
                    testTag = "settings_auto_reply_contacts_only",
                )
            },
            SettingsRowSpec(
                "auto_reply_start",
                stringResource(R.string.settings_auto_reply_start_title),
                "settings_auto_reply_start",
                visible = enabled,
            ) {
                SettingsChoiceRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.settings_auto_reply_start_title),
                    value =
                        if (allDay) {
                            stringResource(R.string.settings_auto_reply_all_day)
                        } else {
                            formatQuietTime(settings.autoReplyStartMinutes)
                        },
                    onClick = { handlers.onAutoReplyTarget(QuietHoursTarget.START) },
                    testTag = "settings_auto_reply_start",
                )
            },
            SettingsRowSpec(
                "auto_reply_end",
                stringResource(R.string.settings_auto_reply_end_title),
                "settings_auto_reply_end",
                visible = enabled,
            ) {
                SettingsChoiceRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.settings_auto_reply_end_title),
                    value =
                        if (allDay) {
                            stringResource(R.string.settings_auto_reply_all_day)
                        } else {
                            formatQuietTime(settings.autoReplyEndMinutes)
                        },
                    onClick = { handlers.onAutoReplyTarget(QuietHoursTarget.END) },
                    testTag = "settings_auto_reply_end",
                )
            },
        )
    return SettingsSectionSpec("auto_reply", "", rows)
}

@Composable
private fun autoBackupSection(
    settings: AppSettings,
    handlers: SettingsSubScreenHandlers,
): SettingsSectionSpec {
    val hasFolder = settings.autoBackupFolderUri.isNotBlank()
    val rows =
        listOf(
            SettingsRowSpec(
                "auto_backup_interval",
                stringResource(R.string.settings_auto_backup_interval_title),
                "settings_auto_backup_interval",
            ) {
                SettingsChoiceRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.settings_auto_backup_interval_title),
                    value = autoBackupLabel(settings.autoBackupIntervalDays),
                    onClick = handlers.onBackupIntervalClick,
                    testTag = "settings_auto_backup_interval",
                )
            },
            SettingsRowSpec(
                "auto_backup_folder",
                stringResource(R.string.settings_auto_backup_folder_title),
                "settings_auto_backup_folder",
            ) {
                SettingsActionRow(
                    icon = Icons.Filled.Folder,
                    title = stringResource(R.string.settings_auto_backup_folder_title),
                    subtitle = autoBackupFolderLabel(settings.autoBackupFolderUri),
                    onClick = handlers.onBackupFolderClick,
                    testTag = "settings_auto_backup_folder",
                )
            },
            SettingsRowSpec(
                "auto_backup_password",
                stringResource(R.string.settings_auto_backup_password_title),
                "settings_auto_backup_password",
            ) {
                SettingsActionRow(
                    icon = Icons.Filled.Password,
                    title = stringResource(R.string.settings_auto_backup_password_title),
                    subtitle =
                        if (settings.autoBackupPassword.isEmpty()) {
                            stringResource(R.string.settings_auto_backup_password_off)
                        } else {
                            stringResource(R.string.settings_auto_backup_password_on)
                        },
                    onClick = handlers.onBackupPasswordClick,
                    testTag = "settings_auto_backup_password",
                )
            },
            SettingsRowSpec(
                "auto_backup_now",
                stringResource(R.string.settings_auto_backup_now_title),
                "settings_auto_backup_now",
                subtitle =
                    if (hasFolder) {
                        stringResource(R.string.settings_auto_backup_now_summary)
                    } else {
                        stringResource(R.string.settings_auto_backup_folder_hint)
                    },
            ) {
                SettingsActionRow(
                    icon = Icons.Filled.Save,
                    title = stringResource(R.string.settings_auto_backup_now_title),
                    subtitle =
                        if (hasFolder) {
                            stringResource(R.string.settings_auto_backup_now_summary)
                        } else {
                            stringResource(R.string.settings_auto_backup_folder_hint)
                        },
                    onClick = handlers.onBackupNow,
                    testTag = "settings_auto_backup_now",
                    enabled = hasFolder,
                )
            },
        )
    return SettingsSectionSpec("auto_backup", "", rows)
}

@Composable
private fun LicensesContent() {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val licenses =
        remember(context) {
            listOf(R.raw.open_source_notices, R.raw.license_apache_2).joinToString("\n\n") { resource ->
                context.resources
                    .openRawResource(resource)
                    .bufferedReader()
                    .use { reader -> reader.readText() }
            }
        }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = spacing.s),
    ) {
        Text(
            text = licenses,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier
                    .padding(horizontal = spacing.m, vertical = spacing.s)
                    .testTag("settings_licenses_text"),
        )
    }
}
