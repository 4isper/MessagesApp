package com.m4isper.messagesapp.presentation.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.settings.components.StringListEditorScreen
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Управление быстрыми ответами: готовые фразы для композера. */
@Composable
fun TemplatesScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = metroViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    StringListEditorScreen(
        title = stringResource(R.string.settings_templates_title),
        items = uiState.templates,
        emptyTitle = stringResource(R.string.templates_empty_title),
        emptySubtitle = stringResource(R.string.templates_empty_subtitle),
        addLabel = stringResource(R.string.templates_add),
        inputLabel = stringResource(R.string.template_input_label),
        saveLabel = stringResource(R.string.blocked_words_save),
        deleteContentDescription = stringResource(R.string.template_delete_a11y),
        onAdd = viewModel::addTemplate,
        onRemove = viewModel::removeTemplate,
        onBack = onBack,
        showBackButton = showBackButton,
        testTagPrefix = "templates",
        modifier = modifier,
    )
}
