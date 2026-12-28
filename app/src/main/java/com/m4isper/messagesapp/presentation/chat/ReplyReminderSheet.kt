package com.m4isper.messagesapp.presentation.chat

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

/** Лист выбора времени напоминания ответить на сообщение. */
@Composable
internal fun ReplyReminderSheet(
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("reply_reminder_sheet"),
    ) {
        Text(
            text = stringResource(R.string.chat_menu_reply_reminder),
            style = MaterialTheme.typography.titleLarge,
        )
        ReplyReminderChoice.entries.forEach { choice ->
            Text(
                text = stringResource(choice.labelRes),
                style = MaterialTheme.typography.bodyLarge,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onPick(choice.untilMillis(System.currentTimeMillis(), zone)) }
                        .padding(vertical = spacing.m)
                        .testTag("reply_reminder_${choice.name.lowercase()}"),
            )
        }
    }
}

private val ReplyReminderChoice.labelRes: Int
    get() =
        when (this) {
            ReplyReminderChoice.HOUR -> R.string.reply_reminder_hour
            ReplyReminderChoice.THREE_HOURS -> R.string.reply_reminder_three_hours
            ReplyReminderChoice.TOMORROW_MORNING -> R.string.reply_reminder_tomorrow
        }
