package com.m4isper.messagesapp.presentation.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.settings.components.StringListEditorScreen
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Запрещённые слова: входящие с ними скрываются и не уведомляют. */
@Composable
fun BlockedWordsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = metroViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    StringListEditorScreen(
        title = stringResource(R.string.blocked_words_title),
        items = uiState.blockedKeywords.sorted(),
        emptyTitle = stringResource(R.string.blocked_words_empty_title),
        emptySubtitle = stringResource(R.string.blocked_words_empty_subtitle),
        addLabel = stringResource(R.string.blocked_words_add),
        inputLabel = stringResource(R.string.blocked_words_input_label),
        saveLabel = stringResource(R.string.blocked_words_save),
        deleteContentDescription = stringResource(R.string.blocked_words_delete_a11y),
        onAdd = viewModel::addBlockedWord,
        onRemove = viewModel::removeBlockedWord,
        onBack = onBack,
        showBackButton = showBackButton,
        testTagPrefix = "blocked_words",
        modifier = modifier,
    )
}
