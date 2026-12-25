package com.m4isper.messagesapp.presentation.settings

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
