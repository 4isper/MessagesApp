package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Выбор SIM над полем ввода: чип с итоговой SIM (выбор диалога, иначе SIM
 * из настроек, иначе «SIM по умолчанию») открывает диалог со списком карт.
 * Показывается при нескольких SIM.
 */
@Composable
fun SimSelector(
    sims: List<SimInfo>,
    chosenSimId: Int?,
    defaultSimId: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dialogOpen by remember { mutableStateOf(false) }
    val spacing = LocalSpacing.current
    val effectiveSimId = chosenSimId ?: defaultSimId
    val selected = sims.firstOrNull { it.subscriptionId == effectiveSimId }
    val label = selected?.label?.takeIf { it.isNotBlank() } ?: stringResource(R.string.chat_sim_default)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.m, end = spacing.m, top = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistChip(
                onClick = { dialogOpen = true },
                label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.SimCard,
                        contentDescription = null,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                },
                modifier = Modifier.testTag("sim_selector"),
            )
        }
    }
    if (dialogOpen) {
        SimPickerDialog(
            sims = sims,
            chosenSimId = chosenSimId,
            defaultSimId = defaultSimId,
            onSelect = { subscriptionId ->
                dialogOpen = false
                onSelect(subscriptionId)
            },
            onDismiss = { dialogOpen = false },
        )
    }
}

@Composable
private fun SimPickerDialog(
    sims: List<SimInfo>,
    chosenSimId: Int?,
    defaultSimId: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val defaultSimLabel = sims.firstOrNull { it.subscriptionId == defaultSimId }?.label?.takeIf { it.isNotBlank() }
    val defaultLabel =
        if (defaultSimLabel == null) {
            stringResource(R.string.chat_sim_default)
        } else {
            stringResource(R.string.chat_sim_default_with, defaultSimLabel)
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_sim_choose_title)) },
        text = {
            Column {
                SimOptionRow(
                    label = defaultLabel,
                    secondary = null,
                    selected = chosenSimId == null,
                    onClick = { onSelect(null) },
                )
                sims.forEachIndexed { index, sim ->
                    SimOptionRow(
                        label = sim.label.ifBlank { stringResource(R.string.chat_sim_fallback, index + 1) },
                        secondary = sim.carrierName.takeIf { it.isNotBlank() && it != sim.label },
                        selected = chosenSimId == sim.subscriptionId,
                        onClick = { onSelect(sim.subscriptionId) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.chat_sim_done)) }
        },
    )
}

@Composable
private fun SimOptionRow(
    label: String,
    secondary: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(modifier = Modifier.width(spacing.s))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (secondary != null) {
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
