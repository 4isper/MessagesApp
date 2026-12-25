package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle

/** Выбор повтора отложенного сообщения и дней недели для «по дням». */
@Composable
internal fun RepeatPicker(
    repeat: RepeatRule,
    repeatDays: Set<DayOfWeek>,
    baseDateMillis: Long,
    tagPrefix: String,
    onChange: (RepeatRule, Set<DayOfWeek>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.schedule_repeat_title),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        ) {
            RepeatRule.entries.forEach { rule ->
                FilterChip(
                    selected = repeat == rule,
                    onClick = {
                        val days =
                            if (rule == RepeatRule.SELECTED_DAYS) {
                                repeatDays.ifEmpty { setOf(weekdayOf(baseDateMillis)) }
                            } else {
                                emptySet()
                            }
                        onChange(rule, days)
                    },
                    label = { Text(stringResource(rule.labelRes())) },
                    modifier =
                        Modifier
                            .padding(end = spacing.xs)
                            .testTag("${tagPrefix}_${rule.name.lowercase()}"),
                )
            }
        }
        if (repeat == RepeatRule.SELECTED_DAYS) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(
                        selected = day in repeatDays,
                        onClick = {
                            val next = if (day in repeatDays) repeatDays - day else repeatDays + day
                            if (next.isNotEmpty()) onChange(repeat, next)
                        },
                        label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                        modifier =
                            Modifier
                                .padding(end = spacing.xs)
                                .testTag("${tagPrefix}_day_${day.name.lowercase()}"),
                    )
                }
            }
        }
    }
}

private fun weekdayOf(millis: Long): DayOfWeek = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).dayOfWeek
