package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Выбор SIM над полем ввода: чип с итоговой SIM (выбор диалога, иначе SIM
 * из настроек, иначе «SIM по умолчанию») открывает нижний лист со списком карт,
 * как листы выбора в настройках «Контактов». Показывается при нескольких SIM.
 */
@Composable
fun SimSelector(
    sims: List<SimInfo>,
    chosenSimId: Int?,
    defaultSimId: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sheetOpen by remember { mutableStateOf(false) }
    val spacing = LocalSpacing.current
    // Та же подпись, что у строки листа: «Default SIM (SIM 1)» или «SIM 2»,
    // с фолбэком на номер позиции, если у карты нет имени.
    val label =
        if (chosenSimId == null) {
            defaultSimDisplayLabel(sims, defaultSimId)
        } else {
            val index = sims.indexOfFirst { it.subscriptionId == chosenSimId }
            if (index >= 0) simDisplayLabel(sims[index], index) else defaultSimDisplayLabel(sims, defaultSimId)
        }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.m, end = spacing.m, top = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistChip(
                onClick = { sheetOpen = true },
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
    if (sheetOpen) {
        SimPickerSheet(
            sims = sims,
            chosenSimId = chosenSimId,
            defaultSimId = defaultSimId,
            onSelect = { subscriptionId ->
                sheetOpen = false
                onSelect(subscriptionId)
            },
            onDismiss = { sheetOpen = false },
        )
    }
}

@Composable
private fun SimPickerSheet(
    sims: List<SimInfo>,
    chosenSimId: Int?,
    defaultSimId: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val options =
        buildList {
            add(
                SimOption(
                    value = null,
                    label = defaultSimDisplayLabel(sims, defaultSimId),
                    secondary = null,
                    testTag = "sim_option_default",
                ),
            )
            sims.forEachIndexed { index, sim ->
                val name = simDisplayLabel(sim, index)
                add(
                    SimOption(
                        value = sim.subscriptionId,
                        label = name,
                        secondary = sim.carrierName.takeIf { it.isNotBlank() && it != name && it != sim.label },
                        testTag = "sim_option_${sim.subscriptionId}",
                    ),
                )
            }
        }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("sim_choice_sheet"),
    ) {
        Text(
            text = stringResource(R.string.chat_sim_choose_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Column(
            modifier =
                Modifier
                    .padding(top = spacing.s)
                    .selectableGroup(),
        ) {
            options.forEach { option ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag(option.testTag)
                            .selectable(
                                selected = chosenSimId == option.value,
                                role = Role.RadioButton,
                                onClick = { onSelect(option.value) },
                            ).heightIn(min = spacing.xxl + spacing.xl)
                            .padding(vertical = spacing.xs),
                ) {
                    RadioButton(
                        selected = chosenSimId == option.value,
                        onClick = null,
                    )
                    Column(modifier = Modifier.padding(start = spacing.s)) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (option.secondary != null) {
                            Text(
                                text = option.secondary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Имя SIM для строки листа и чипа: имя карты, иначе «SIM <позиция>». */
@Composable
internal fun simDisplayLabel(
    sim: SimInfo,
    index: Int,
): String = sim.label.ifBlank { stringResource(R.string.chat_sim_fallback, index + 1) }

/** Подпись режима «SIM по умолчанию»: «Default SIM (SIM 1)» или просто «Default SIM». */
@Composable
internal fun defaultSimDisplayLabel(
    sims: List<SimInfo>,
    defaultSimId: Int?,
): String {
    val index = sims.indexOfFirst { it.subscriptionId == defaultSimId }
    return if (index >= 0) {
        stringResource(R.string.chat_sim_default_with, simDisplayLabel(sims[index], index))
    } else {
        stringResource(R.string.chat_sim_default)
    }
}

private data class SimOption(
    val value: Int?,
    val label: String,
    val secondary: String?,
    val testTag: String,
)
