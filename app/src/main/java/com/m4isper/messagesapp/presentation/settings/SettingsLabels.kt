package com.m4isper.messagesapp.presentation.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ThemeMode

internal fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }

internal fun AccentColor.labelRes(): Int =
    when (this) {
        AccentColor.TEAL -> R.string.accent_teal
        AccentColor.BLUE -> R.string.accent_blue
        AccentColor.GREEN -> R.string.accent_green
        AccentColor.VIOLET -> R.string.accent_violet
        AccentColor.ROSE -> R.string.accent_rose
    }

/** Какую границу тихих часов редактирует диалог выбора времени. */
internal enum class QuietHoursTarget {
    START,
    END,
    WEEKEND_START,
    WEEKEND_END,
}

internal fun quietHoursPickTitle(target: QuietHoursTarget): Int =
    when (target) {
        QuietHoursTarget.START -> R.string.settings_quiet_hours_start_pick
        QuietHoursTarget.END -> R.string.settings_quiet_hours_end_pick
        QuietHoursTarget.WEEKEND_START -> R.string.settings_quiet_hours_weekend_start_pick
        QuietHoursTarget.WEEKEND_END -> R.string.settings_quiet_hours_weekend_end_pick
    }

internal fun quietHoursInitialMinutes(
    settings: AppSettings,
    target: QuietHoursTarget,
): Int =
    when (target) {
        QuietHoursTarget.START -> settings.quietHoursStartMinutes
        QuietHoursTarget.END -> settings.quietHoursEndMinutes
        QuietHoursTarget.WEEKEND_START -> settings.quietHoursWeekendStartMinutes
        QuietHoursTarget.WEEKEND_END -> settings.quietHoursWeekendEndMinutes
    }

@StringRes
internal fun settingsSubScreenTitleRes(subScreen: SettingsSubScreen): Int =
    when (subScreen) {
        SettingsSubScreen.QUIET_HOURS -> R.string.settings_quiet_hours_title
        SettingsSubScreen.AUTO_REPLY -> R.string.settings_auto_reply_title
        SettingsSubScreen.AUTO_BACKUP -> R.string.settings_auto_backup_title
        SettingsSubScreen.LICENSES -> R.string.settings_licenses_title
    }

/** Текущее окно тихих часов в строке настроек: «Off» или «23:00–07:00». */
@Composable
internal fun quietHoursSummary(settings: AppSettings): String =
    if (!settings.quietHoursEnabled) {
        stringResource(R.string.settings_reminder_off)
    } else {
        "${formatQuietTime(settings.quietHoursStartMinutes)}–${formatQuietTime(settings.quietHoursEndMinutes)}"
    }

/** Текущее окно автоответа в строке настроек: «Off», «All day» или время начала и конца. */
@Composable
internal fun autoReplySummary(settings: AppSettings): String =
    when {
        !settings.autoReplyEnabled -> stringResource(R.string.settings_reminder_off)
        settings.autoReplyStartMinutes == settings.autoReplyEndMinutes ->
            stringResource(R.string.settings_auto_reply_all_day)
        else -> "${formatQuietTime(settings.autoReplyStartMinutes)}–${formatQuietTime(settings.autoReplyEndMinutes)}"
    }
