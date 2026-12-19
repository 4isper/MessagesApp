package com.m4isper.messagesapp.presentation.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.AppSearchField
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/**
 * Выбор языка приложения: системный язык, затем все переведённые языки
 * с поиском по названию, самоназванию и коду. Выбор применяется сразу.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    onRestartRequired: () -> Unit = {},
    viewModel: LanguageViewModel = metroViewModel(),
) {
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uiLocale = LocalConfiguration.current.locales[0]
    var query by rememberSaveable { mutableStateOf("") }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val allOptions = remember(uiLocale) { languageOptions(uiLocale) }
    val options = remember(allOptions, query) { filterLanguageOptions(allOptions, query) }
    val systemLabel = stringResource(R.string.settings_language_system)
    val showSystem = query.isBlank() || systemLabel.contains(query.trim(), ignoreCase = true)
    val closeSearch = {
        query = ""
        searchExpanded = false
    }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            BoxWithConstraints {
                val titleInset =
                    if (showBackButton) {
                        0.dp
                    } else {
                        ((maxWidth - spacing.contentMaxWidth) / 2 - spacing.xs).coerceAtLeast(0.dp)
                    }
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.settings_language),
                            modifier = Modifier.padding(start = titleInset),
                        )
                    },
                    navigationIcon = {
                        if (showBackButton) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("language_back_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.chat_back),
                                )
                            }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Поле поиска — инструмент экрана: остаётся на месте, пока список прокручивается.
                Surface(color = MaterialTheme.colorScheme.surface) {
                    AppSearchField(
                        query = query,
                        expanded = searchExpanded,
                        onQueryChange = { query = it },
                        onExpandedChange = { expanded -> if (expanded) searchExpanded = true },
                        onClose = closeSearch,
                    )
                }
                if (options.isEmpty() && !showSystem) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(top = spacing.xxl),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        EmptyState(
                            icon = Icons.Filled.SearchOff,
                            title = stringResource(R.string.language_search_empty, query.trim()),
                        )
                    }
                } else {
                    LanguageList(
                        options = options,
                        showSystem = showSystem,
                        systemLabel = systemLabel,
                        selectedTag = uiState.language,
                        onSelect = { tag ->
                            viewModel.chooseLanguage(tag)
                            if (viewModel.restartRequired) onRestartRequired()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageList(
    options: List<LanguageOption>,
    showSystem: Boolean,
    systemLabel: String,
    selectedTag: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = spacing.s),
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.m),
        ) {
            Column(modifier = Modifier.selectableGroup()) {
                if (showSystem) {
                    LanguageRow(
                        title = systemLabel,
                        subtitle = null,
                        selected = selectedTag.isEmpty(),
                        onClick = { onSelect("") },
                        testTag = "language_system",
                    )
                }
                options.forEach { option ->
                    LanguageRow(
                        title = option.title,
                        subtitle = option.nativeName.takeIf { !it.equals(option.title, ignoreCase = true) },
                        selected = selectedTag == option.tag,
                        onClick = { onSelect(option.tag) },
                        testTag = "language_${option.tag}",
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(horizontal = spacing.l, vertical = spacing.m)
                .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = spacing.m).weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
