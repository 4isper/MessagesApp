package com.m4isper.messagesapp.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.ui.theme.BrandIcon
import com.m4isper.messagesapp.ui.theme.BrandIcons
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import kotlinx.coroutines.flow.drop

/**
 * Поле поиска в стиле M3 SearchBar: свёрнуто — однострочная поверхность,
 * в фокусе — режим поиска со стрелкой назад, которая закрывает поиск.
 * [trailing] — дополнительные иконки в правой части (действия панели).
 * [focusRequest] — увеличение счётчика ставит фокус в поле: так поиск открывают
 * горячие клавиши, когда поле раскрылось без касания.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSearchField(
    query: String,
    expanded: Boolean,
    onQueryChange: (String) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequest: Int = 0,
    trailing: @Composable () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    val textFieldState = remember { TextFieldState(query) }
    val searchBarState = rememberSearchBarState()
    val inputFocusRequester = remember { FocusRequester() }

    LaunchedEffect(expanded) {
        if (expanded) searchBarState.animateToExpanded() else searchBarState.animateToCollapsed()
    }

    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) {
            searchBarState.animateToExpanded()
            ignoreFailure { inputFocusRequester.requestFocus() }
        }
    }

    // Поле само раскрывается на фокус, клик и набор текста (контракт M3) —
    // экранный режим поиска следует за его состоянием.
    LaunchedEffect(searchBarState) {
        snapshotFlow { searchBarState.targetValue }
            .collect { value ->
                if (value == SearchBarValue.Expanded) onExpandedChange(true)
            }
    }

    // Правки поля — источник запроса. Первая эмиссия повторяет уже известный
    // запрос: её пропускаем, чтобы не будить подписчиков пустым событием.
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .drop(1)
            .collect(onQueryChange)
    }

    // Запрос снаружи сбрасывается только кнопкой закрытия — пустой строкой.
    LaunchedEffect(query) {
        if (query.isEmpty() && textFieldState.text.isNotEmpty()) {
            textFieldState.clearText()
        }
    }

    // InputField не рисует собственную подложку: её даёт обёртка SearchBar.
    // Поле стоит отдельно в топбаре, поэтому подложку и форму берём у SearchBar сами.
    Surface(
        shape = SearchBarDefaults.inputFieldShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.s),
    ) {
        SearchBarDefaults.InputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            onSearch = { onClose() },
            placeholder = { Text(stringResource(R.string.search_label)) },
            leadingIcon = {
                if (expanded) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("search_back_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_close_search),
                        )
                    }
                } else {
                    BrandIcon(
                        imageVector = BrandIcons.Search,
                        contentDescription = null,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (textFieldState.text.isNotEmpty()) {
                        IconButton(onClick = { textFieldState.clearText() }) {
                            Icon(
                                Icons.Filled.Clear,
                                contentDescription = stringResource(R.string.action_clear_search),
                            )
                        }
                    }
                    trailing()
                }
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(inputFocusRequester)
                    .testTag("search_field"),
        )
    }
}
