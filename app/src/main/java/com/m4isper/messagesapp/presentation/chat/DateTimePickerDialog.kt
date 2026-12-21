package com.m4isper.messagesapp.presentation.chat

import android.text.format.DateFormat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Двухшаговый выбор произвольного времени отправки: дата (прошедшие дни
 * недоступны), затем время. Итог — epoch-миллисекунды в системном часовом поясе.
 */
@Composable
internal fun DateTimePickerDialog(
    onPicked: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    val date = selectedDate
    if (date == null) {
        DateStep(onDatePicked = { selectedDate = it }, onDismiss = onDismiss)
    } else {
        TimeStep(
            selectedDate = date,
            onConfirm = onPicked,
            onDismiss = onDismiss,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateStep(
    onDatePicked: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val todayUtc =
        remember {
            LocalDate
                .now()
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = todayUtc,
            selectableDates =
                remember(todayUtc) {
                    object : SelectableDates {
                        override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= todayUtc
                    }
                },
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onDatePicked(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                },
                enabled = state.selectedDateMillis != null,
                modifier = Modifier.testTag("schedule_date_confirm"),
            ) {
                Text(stringResource(R.string.dialog_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    ) {
        DatePicker(
            state = state,
            title = { Text(stringResource(R.string.schedule_pick_date)) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeStep(
    selectedDate: LocalDate,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val now = remember { LocalTime.now() }
    val state =
        rememberTimePickerState(
            initialHour = now.hour,
            initialMinute = now.minute,
            is24Hour = DateFormat.is24HourFormat(context),
        )
    val sendAtMillis =
        selectedDate
            .atTime(
                state.hour,
                state.minute,
            ).atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    val valid = sendAtMillis > System.currentTimeMillis()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.schedule_pick_time)) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(sendAtMillis) },
                enabled = valid,
                modifier = Modifier.testTag("schedule_time_confirm"),
            ) {
                Text(stringResource(R.string.schedule_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
