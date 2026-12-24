package com.m4isper.messagesapp.presentation.forward

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Правила пересылки входящих SMS/MMS на другой номер: маска и/или слово → адресат. */
@Composable
fun ForwardRulesScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ForwardRulesViewModel = metroViewModel(),
) {
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val rules = uiState.rules.rules
    var adding by remember { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("forward_rules_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.forward_rules_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "forward_rules_back",
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = spacing.s),
            ) {
                Text(
                    text = stringResource(R.string.forward_rules_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s),
                )
                if (rules.isEmpty()) {
                    Text(
                        text = stringResource(R.string.forward_rules_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.m),
                    )
                } else {
                    rules.forEach { rule ->
                        ForwardRuleCard(
                            rule = rule,
                            onToggle = { enabled -> viewModel.setEnabled(rule.id, enabled) },
                            onRemove = { viewModel.removeRule(rule.id) },
                        )
                    }
                }
                Button(
                    onClick = { adding = true },
                    modifier =
                        Modifier
                            .padding(
                                horizontal = spacing.m,
                                vertical = spacing.s,
                            ).testTag("forward_rule_add"),
                ) {
                    Text(stringResource(R.string.forward_rule_add))
                }
                Text(
                    text = stringResource(R.string.forward_rule_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s),
                )
            }
        }
    }
    if (adding) {
        ForwardRuleDialog(
            onSave = { mask, keyword, target, simChoice ->
                viewModel.addRule(mask, keyword, target, simChoice)
                adding = false
            },
            onDismiss = { adding = false },
        )
    }
}

@Composable
private fun ForwardRuleCard(
    rule: ForwardRule,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = spacing.m,
                    vertical = spacing.xs,
                ).testTag("forward_rule_item"),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.m, top = spacing.s, bottom = spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (rule.sourcePattern.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.forward_rule_from, rule.sourcePattern),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (rule.keyword.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.forward_rule_contains, rule.keyword),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(R.string.forward_rule_to, rule.target),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (rule.simChoice == ForwardSimChoice.DEFAULT) {
                    Text(
                        text =
                            stringResource(
                                R.string.forward_rule_sim_label,
                                stringResource(R.string.forward_rule_sim_default),
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("forward_rule_enabled"),
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("forward_rule_delete"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.forward_rule_delete),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun ForwardRuleDialog(
    onSave: (String, String, String, ForwardSimChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    var source by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var simChoice by remember { mutableStateOf(ForwardSimChoice.INCOMING) }
    val canSave = (source.isNotBlank() || keyword.isNotBlank()) && target.any(Char::isDigit)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.forward_rule_dialog_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text(stringResource(R.string.forward_rule_source_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("forward_rule_source"),
                )
                Spacer(modifier = Modifier.heightIn(min = spacing.xs))
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text(stringResource(R.string.forward_rule_keyword_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("forward_rule_keyword"),
                )
                Spacer(modifier = Modifier.heightIn(min = spacing.xs))
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text(stringResource(R.string.forward_rule_target_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("forward_rule_target"),
                )
                Spacer(modifier = Modifier.heightIn(min = spacing.xs))
                Text(
                    text = stringResource(R.string.forward_rule_sim_title),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    ForwardSimChoice.entries.forEach { choice ->
                        FilterChip(
                            selected = simChoice == choice,
                            onClick = { simChoice = choice },
                            label = {
                                Text(
                                    stringResource(
                                        if (choice == ForwardSimChoice.INCOMING) {
                                            R.string.forward_rule_sim_incoming
                                        } else {
                                            R.string.forward_rule_sim_default
                                        },
                                    ),
                                )
                            },
                            modifier = Modifier.testTag("forward_rule_sim_${choice.name.lowercase()}"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(source, keyword, target, simChoice) },
                enabled = canSave,
                modifier = Modifier.testTag("forward_rule_save"),
            ) {
                Text(stringResource(R.string.scheduled_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
