package com.m4isper.messagesapp.presentation.settings.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.util.ignoreFailure
import kotlinx.coroutines.flow.drop

/**
 * Верхняя панель в режиме поиска по настройкам: поле вместо заголовка,
 * стрелка назад закрывает поиск, крестик очищает запрос. Панель не занимает
 * место в списке, пока поиск закрыт, — в свёрнутом виде это иконка в шапке.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textState = rememberTextFieldState(initialText = query)
    val inputFocusRequester = remember { FocusRequester() }
    // Открыли поиск — сразу можно печатать. Возврат из подэкрана с уже готовым
    // запросом клавиатуру не поднимает, чтобы результаты остались видны.
    LaunchedEffect(Unit) {
        if (query.isEmpty()) ignoreFailure { inputFocusRequester.requestFocus() }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }.drop(1).collect(onQueryChange)
    }
    TopAppBar(
        modifier = modifier,
        navigationIcon = {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("settings_search_back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_close_search),
                )
            }
        },
        title = {
            BasicTextField(
                state = textState,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocusRequester)
                        .testTag("settings_search"),
                decorator = { innerTextField ->
                    Box {
                        if (textState.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.settings_search_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                // Панель фиксированной высоты: при крупном шрифте подсказка
                                // не переносится, иначе вылезает за пределы панели.
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
        },
        actions = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { textState.clearText() },
                    modifier = Modifier.testTag("settings_search_clear"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_clear_search),
                    )
                }
            }
        },
    )
}
