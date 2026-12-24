package com.m4isper.messagesapp.presentation.archive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.normalizeSpamPattern
import com.m4isper.messagesapp.presentation.spam.SpamStringSection
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Правила автоматической архивации входящих: слова и маски номеров. */
@Composable
fun ArchiveRulesScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ArchiveRulesViewModel = metroViewModel(),
) {
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val rules = uiState.rules
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("archive_rules_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.archive_rules_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "archive_rules_back",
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
                SpamStringSection(
                    icon = Icons.Filled.Tag,
                    title = stringResource(R.string.archive_rules_keywords_title),
                    summary = stringResource(R.string.archive_rules_keywords_summary),
                    items = rules.keywords.sorted(),
                    inputLabel = stringResource(R.string.archive_rules_input_keyword),
                    addDescription = stringResource(R.string.archive_rules_add_keyword),
                    addEnabled = { it.isNotBlank() },
                    invalidMessage = null,
                    inputTransform = { it.trim() },
                    prefix = "archive_keyword",
                    onAdd = viewModel::addKeyword,
                    onRemove = viewModel::removeKeyword,
                )
                SpamStringSection(
                    icon = Icons.Filled.Block,
                    title = stringResource(R.string.archive_rules_patterns_title),
                    summary = stringResource(R.string.archive_rules_patterns_summary),
                    items = rules.patterns.sorted(),
                    inputLabel = stringResource(R.string.archive_rules_input_pattern),
                    addDescription = stringResource(R.string.archive_rules_add_pattern),
                    addEnabled = { normalizeSpamPattern(it) != null },
                    invalidMessage = stringResource(R.string.archive_rules_invalid_pattern),
                    inputTransform = { normalizeSpamPattern(it).orEmpty() },
                    prefix = "archive_pattern",
                    onAdd = viewModel::addPattern,
                    onRemove = viewModel::removePattern,
                )
                Text(
                    text = stringResource(R.string.archive_rules_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s),
                )
            }
        }
    }
}
