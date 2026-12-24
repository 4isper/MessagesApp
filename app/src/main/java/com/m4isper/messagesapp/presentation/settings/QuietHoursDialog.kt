package com.m4isper.messagesapp.presentation.settings

import android.text.format.DateFormat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.QuietHours

/** Диалог выбора границы тихих часов: часы и минуты в системном формате 12/24 ч. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuietHoursTimeDialog(
    title: String,
    initialMinutes: Int,
    confirmTestTag: String,
    onPicked: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val normalized = QuietHours.normalizeMinutes(initialMinutes)
    val state =
        rememberTimePickerState(
            initialHour = normalized / QuietHours.MINUTES_PER_HOUR,
            initialMinute = normalized % QuietHours.MINUTES_PER_HOUR,
            is24Hour = DateFormat.is24HourFormat(context),
        )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(
                onClick = { onPicked(state.hour * QuietHours.MINUTES_PER_HOUR + state.minute) },
                modifier = Modifier.testTag(confirmTestTag),
            ) {
                Text(stringResource(R.string.dialog_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        modifier = Modifier.testTag("quiet_hours_time_dialog"),
    )
}

/** Время границы тихих часов в виде ЧЧ:ММ; значения вне суток приводятся к допустимым. */
internal fun formatQuietTime(minutes: Int): String {
    val normalized = QuietHours.normalizeMinutes(minutes)
    val hour = normalized / QuietHours.MINUTES_PER_HOUR
    val minute = normalized % QuietHours.MINUTES_PER_HOUR
    return "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
}
