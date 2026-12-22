package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.DeliveryState
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.presentation.chat.components.simDisplayLabel
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import java.time.ZoneId

@Composable
internal fun MessageDetailsDialog(
    message: Message,
    sims: List<SimInfo>,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val timePattern = rememberTimePattern()
    val address = message.address.displayLabel()
    val sender = message.senderLabel.ifBlank { message.address }.displayLabel()
    val simIndex = sims.indexOfFirst { it.subscriptionId == message.subscriptionId }
    val simValue = if (simIndex >= 0) simDisplayLabel(sims[simIndex], simIndex) else null
    val timeValue = formatMessageDateTime(message.timestampMillis, zone, locale, timePattern)
    val statusValue = if (message.isOutgoing) messageStatusText(message) else ""
    val rows: List<Pair<Int, String>> =
        buildList {
            if (message.isOutgoing) {
                add(R.string.chat_detail_to to address)
            } else {
                add(R.string.chat_detail_from to sender)
            }
            simValue?.let { add(R.string.chat_detail_sim to it) }
            add(R.string.chat_detail_time to timeValue)
            add(R.string.chat_detail_type to if (message.isMms) "MMS" else "SMS")
            if (statusValue.isNotEmpty()) add(R.string.chat_detail_status to statusValue)
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_message_details_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                val stacked = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
                rows.forEach { (labelRes, value) ->
                    DetailRow(label = stringResource(labelRes), value = value, stacked = stacked)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("message_details_close"),
            ) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

/**
 * Строка «подпись — значение»: обычно в две колонки, а при крупном шрифте значение
 * встаёт под подписью во всю ширину, чтобы номера и даты не рвались посреди слова.
 */
@Composable
private fun DetailRow(
    label: String,
    value: String,
    stacked: Boolean,
) {
    if (stacked) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(DETAILS_LABEL_WEIGHT),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(DETAILS_VALUE_WEIGHT),
        )
    }
}

@Composable
private fun messageStatusText(message: Message): String =
    when {
        message.status == MessageStatus.FAILED -> stringResource(R.string.chat_status_failed)
        message.status == MessageStatus.SENDING -> stringResource(R.string.chat_status_sending)
        message.status == MessageStatus.SENT && message.delivery == DeliveryState.READ ->
            stringResource(R.string.chat_status_read)
        message.status == MessageStatus.SENT && message.delivery == DeliveryState.DELIVERED ->
            stringResource(R.string.chat_status_delivered)
        message.status == MessageStatus.SENT && message.delivery == DeliveryState.FAILED ->
            stringResource(R.string.chat_status_not_delivered)
        message.status == MessageStatus.SENT -> stringResource(R.string.chat_status_sent)
        else -> ""
    }

private const val DETAILS_LABEL_WEIGHT = 1f
private const val DETAILS_VALUE_WEIGHT = 1.6f
private const val LARGE_FONT_SCALE = 1.5f
