package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Лист быстрых ответов: тап вставляет фразу в черновик. */
@Composable
fun TemplatesSheet(
    templates: List<String>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("templates_sheet"),
    ) {
        Text(
            text = stringResource(R.string.chat_templates_title),
            style = MaterialTheme.typography.titleLarge,
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(top = spacing.s).heightIn(max = SHEET_LIST_MAX_HEIGHT),
        ) {
            items(items = templates, key = { template -> template }) { template ->
                Text(
                    text = template,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(template) }
                            .padding(vertical = spacing.m)
                            .testTag("template_option"),
                )
            }
        }
    }
}

/** Лист выбора времени отложенной отправки: быстрые варианты и произвольные дата/время. */
@Composable
fun ScheduleSheet(
    onPickAt: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    var pickingDateTime by remember { mutableStateOf(false) }
    val options =
        listOf(
            stringResource(R.string.schedule_in_1h) to HOUR_MS,
            stringResource(R.string.schedule_in_3h) to HOUR_MS * 3,
            stringResource(R.string.schedule_in_1d) to HOUR_MS * 24,
        )
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("schedule_sheet"),
    ) {
        Text(
            text = stringResource(R.string.chat_schedule_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Column(modifier = Modifier.padding(top = spacing.s)) {
            options.forEach { (label, delay) ->
                ScheduleOption(
                    label = label,
                    testTag = "schedule_option",
                ) { onPickAt(System.currentTimeMillis() + delay) }
            }
            ScheduleOption(
                label = stringResource(R.string.schedule_pick_datetime),
                testTag = "schedule_custom",
            ) { pickingDateTime = true }
        }
    }
    if (pickingDateTime) {
        DateTimePickerDialog(
            onPicked = { sendAtMillis ->
                pickingDateTime = false
                onPickAt(sendAtMillis)
            },
            onDismiss = { pickingDateTime = false },
        )
    }
}

@Composable
private fun ScheduleOption(
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = spacing.m)
                .testTag(testTag),
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

private val SHEET_LIST_MAX_HEIGHT = 420.dp
private const val HOUR_MS = 60 * 60 * 1000L
