package com.m4isper.messagesapp.presentation.chat

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.RepeatRule
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** Подпись правила повтора отложенного SMS. */
@StringRes
internal fun RepeatRule.labelRes(): Int =
    when (this) {
        RepeatRule.NONE -> R.string.repeat_none
        RepeatRule.DAILY -> R.string.repeat_daily
        RepeatRule.WEEKDAYS -> R.string.repeat_weekdays
        RepeatRule.SELECTED_DAYS -> R.string.repeat_selected_days
        RepeatRule.WEEKLY -> R.string.repeat_weekly
        RepeatRule.MONTHLY -> R.string.repeat_monthly
        RepeatRule.YEARLY -> R.string.repeat_yearly
    }

/** Подпись правила с перечислением выбранных дней недели для «по дням». */
@Composable
internal fun repeatLabelText(
    repeat: RepeatRule,
    repeatDays: Set<DayOfWeek>,
    locale: Locale,
): String {
    val base = stringResource(repeat.labelRes())
    if (repeat != RepeatRule.SELECTED_DAYS || repeatDays.isEmpty()) return base
    val days =
        DayOfWeek.entries
            .filter { day -> day in repeatDays }
            .joinToString(", ") { day -> day.getDisplayName(TextStyle.SHORT, locale) }
    return "$base: $days"
}
