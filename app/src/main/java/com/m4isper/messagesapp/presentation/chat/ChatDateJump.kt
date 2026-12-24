package com.m4isper.messagesapp.presentation.chat

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.Message
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Ключ сообщения, к которому прыгает «К дате»: первое не раньше начала дня, иначе последнее. */
internal fun jumpToDateKey(
    messages: List<Message>,
    dayStartMillis: Long,
): String? =
    when {
        messages.isEmpty() -> null
        else -> (messages.firstOrNull { it.timestampMillis >= dayStartMillis } ?: messages.last()).stableKey
    }

/** Дата из DatePicker приходит как UTC-полночь; переводим её в начало дня системного пояса. */
internal fun utcDateMillisToLocalDayStart(
    utcMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Long =
    Instant
        .ofEpochMilli(utcMillis)
        .atZone(ZoneOffset.UTC)
        .toLocalDate()
        .atStartOfDay(zone)
        .toInstant()
        .toEpochMilli()

/** Диалог выбора даты для перехода в длинной переписке. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatDateJumpDialog(
    onPicked: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val todayUtc =
        LocalDate
            .now()
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    val state = rememberDatePickerState(initialSelectedDateMillis = todayUtc)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onPicked(utcDateMillisToLocalDayStart(millis))
                    }
                },
                enabled = state.selectedDateMillis != null,
                modifier = Modifier.testTag("chat_date_confirm"),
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
            title = { Text(stringResource(R.string.chat_menu_go_to_date)) },
        )
    }
}
