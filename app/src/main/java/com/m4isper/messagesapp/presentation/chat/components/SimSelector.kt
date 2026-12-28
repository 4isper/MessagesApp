package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Подпись бейджа SIM в служебной строке композера: null при одной карте,
 * иначе выбранная карта диалога или SIM по умолчанию.
 */
@Composable
internal fun simBadgeLabel(
    sims: List<SimInfo>,
    chosenSimId: Int?,
    defaultSimId: Int?,
): String? =
    when {
        sims.size <= 1 -> null
        chosenSimId == null -> defaultSimDisplayLabel(sims, defaultSimId)
        else -> {
            val index = sims.indexOfFirst { it.subscriptionId == chosenSimId }
            if (index >= 0) simDisplayLabel(sims[index], index) else defaultSimDisplayLabel(sims, defaultSimId)
        }
    }

/** Компактный бейдж выбранной SIM в служебной строке; открывает лист выбора. */
@Composable
internal fun SimBadge(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val a11y = stringResource(R.string.chat_sim_badge_a11y, label)
    Box(
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = a11y }
                .testTag("sim_selector"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = spacing.s, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Filled.SimCard,
                    contentDescription = null,
                    modifier = Modifier.size(SIM_BADGE_ICON_SIZE),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = SIM_BADGE_LABEL_MAX_WIDTH),
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(SIM_BADGE_ARROW_SIZE),
                )
            }
        }
    }
}

/** Нижний лист выбора SIM: «как по умолчанию» плюс активные карты с радиокнопками. */
@Composable
internal fun SimPickerSheet(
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

/** Имя SIM для строки листа и бейджа: имя карты, иначе «SIM <позиция>». */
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

private val SIM_BADGE_ICON_SIZE = 14.dp
private val SIM_BADGE_ARROW_SIZE = 16.dp
private val SIM_BADGE_LABEL_MAX_WIDTH = 112.dp
