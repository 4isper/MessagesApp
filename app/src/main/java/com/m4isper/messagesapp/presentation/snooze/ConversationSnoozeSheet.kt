package com.m4isper.messagesapp.presentation.snooze

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import java.time.ZoneId

/** Лист выбора срока, на который чат прячется из списка и уведомлений. */
@Composable
fun ConversationSnoozeSheet(
    onSnooze: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("snooze_sheet"),
    ) {
        Text(
            text = stringResource(R.string.chat_menu_snooze),
            style = MaterialTheme.typography.titleLarge,
        )
        SnoozeChoice.entries.forEach { choice ->
            Text(
                text = stringResource(choice.labelRes),
                style = MaterialTheme.typography.bodyLarge,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSnooze(choice.untilMillis(System.currentTimeMillis(), zone)) }
                        .padding(vertical = spacing.m)
                        .testTag("snooze_option_${choice.name.lowercase()}"),
            )
        }
    }
}

private val SnoozeChoice.labelRes: Int
    get() =
        when (this) {
            SnoozeChoice.HOUR -> R.string.snooze_option_hour
            SnoozeChoice.EIGHT_HOURS -> R.string.snooze_option_eight_hours
            SnoozeChoice.TOMORROW_MORNING -> R.string.snooze_option_tomorrow
            SnoozeChoice.WEEK -> R.string.snooze_option_week
        }
