package com.m4isper.messagesapp.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Верхняя панель вложенного экрана: стрелка назад, когда экран открыт
 * отдельной страницей, и заголовок по левой границе читаемой колонки —
 * так же, как карточки контента под панелью.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScreenTopBar(
    title: String,
    showBackButton: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backTestTag: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val spacing = LocalSpacing.current
    BoxWithConstraints {
        // Без стрелки заголовок встаёт по колонке контента: иначе на широком
        // окне он липнет к краю, а карточки стоят по центру.
        val titleInset =
            if (showBackButton) {
                0.dp
            } else {
                ((maxWidth - spacing.contentMaxWidth) / 2 - spacing.xs).coerceAtLeast(0.dp)
            }
        TopAppBar(
            title = {
                Text(
                    text = title,
                    modifier = Modifier.padding(start = titleInset),
                )
            },
            navigationIcon = {
                // На широком окне раздел уже выбран в списке слева: стрелка дублирует навигацию.
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = backTestTag?.let { Modifier.testTag(it) } ?: Modifier,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.chat_back),
                        )
                    }
                }
            },
            actions = actions,
            modifier = modifier,
        )
    }
}
