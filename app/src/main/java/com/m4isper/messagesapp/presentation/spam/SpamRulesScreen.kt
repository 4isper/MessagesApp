package com.m4isper.messagesapp.presentation.spam

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.normalizeSpamPattern
import com.m4isper.messagesapp.presentation.settings.components.SettingsSection
import com.m4isper.messagesapp.presentation.settings.components.SettingsSwitch
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Правила папки «Спам»: неизвестные отправители, ключевые слова и маски номеров. */
@Composable
fun SpamRulesScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: SpamViewModel = metroViewModel(),
) {
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val rules = uiState.rules
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("spam_rules_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.spam_rules_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "spam_rules_back",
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
                SettingsSection(title = stringResource(R.string.spam_title)) {
                    SettingsSwitch(
                        icon = Icons.Filled.Block,
                        label = stringResource(R.string.spam_unknown_title),
                        description = stringResource(R.string.spam_unknown_summary),
                        checked = rules.filterUnknownSenders,
                        onCheckedChange = viewModel::setUnknownSenders,
                        testTag = "spam_unknown_switch",
                    )
                }
                SpamStringSection(
                    icon = Icons.Filled.Tag,
                    title = stringResource(R.string.spam_keywords_title),
                    summary = stringResource(R.string.spam_keywords_summary),
                    items = rules.keywords.sorted(),
                    inputLabel = stringResource(R.string.spam_input_keyword),
                    addDescription = stringResource(R.string.spam_add_keyword),
                    addEnabled = { it.isNotBlank() },
                    invalidMessage = null,
                    inputTransform = { it.trim() },
                    prefix = "spam_keyword",
                    onAdd = viewModel::addKeyword,
                    onRemove = viewModel::removeKeyword,
                )
                SpamStringSection(
                    icon = Icons.Filled.Block,
                    title = stringResource(R.string.spam_patterns_title),
                    summary = stringResource(R.string.spam_patterns_summary),
                    items = rules.patterns.sorted(),
                    inputLabel = stringResource(R.string.spam_input_pattern),
                    addDescription = stringResource(R.string.spam_add_pattern),
                    addEnabled = { normalizeSpamPattern(it) != null },
                    invalidMessage = stringResource(R.string.spam_invalid_pattern),
                    inputTransform = { normalizeSpamPattern(it).orEmpty() },
                    prefix = "spam_pattern",
                    onAdd = viewModel::addPattern,
                    onRemove = viewModel::removePattern,
                )
                Text(
                    text = stringResource(R.string.spam_rules_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s),
                )
            }
        }
    }
}

@Composable
internal fun SpamStringSection(
    icon: ImageVector,
    title: String,
    summary: String,
    items: List<String>,
    inputLabel: String,
    addDescription: String,
    addEnabled: (String) -> Boolean,
    invalidMessage: String?,
    inputTransform: (String) -> String,
    prefix: String,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val spacing = LocalSpacing.current
    var input by remember { mutableStateOf("") }
    val valid = addEnabled(input)
    val showError = invalidMessage != null && input.isNotBlank() && !valid
    SettingsSection(title = title) {
        Column(modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s)) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier =
                            Modifier
                                .weight(1f)
                                .padding(vertical = spacing.xs)
                                .testTag("${prefix}_item"),
                    )
                    IconButton(
                        onClick = { onRemove(item) },
                        modifier = Modifier.testTag("${prefix}_delete"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.spam_delete_item_a11y),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(inputLabel) },
                    singleLine = true,
                    isError = showError,
                    supportingText =
                        if (showError && invalidMessage != null) {
                            { Text(invalidMessage) }
                        } else {
                            null
                        },
                    modifier = Modifier.weight(1f).testTag("${prefix}_input"),
                )
                IconButton(
                    onClick = {
                        val cleaned = inputTransform(input)
                        if (addEnabled(cleaned)) {
                            onAdd(cleaned)
                            input = ""
                        }
                    },
                    enabled = valid,
                    modifier = Modifier.testTag("${prefix}_add"),
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = addDescription)
                }
            }
        }
    }
}
