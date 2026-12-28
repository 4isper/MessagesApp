package com.m4isper.messagesapp.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Тег корня содержимого листа для тестов горячих клавиш. */
internal const val BOTTOM_SHEET_TAG = "app_bottom_sheet"

/**
 * Общая оболочка нижнего листа: выбор и ввод не прячутся в тесный диалог.
 * Лист раскрывается сразу, а [imePadding] поднимает содержимое над клавиатурой:
 * нижняя панель действий остаётся на виду, пока список прокручивается.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = LocalSpacing.current
    val sheetFocusRequester = remember { FocusRequester() }
    // Лист живёт в отдельном окне и Esc сам в «назад» не превращает: корень листа
    // держит фокус и закрывает лист по Esc, как это делают диалоги.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        ignoreFailure { sheetFocusRequester.requestFocus() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { event ->
                        if (event.isEscapeKey()) {
                            onDismissRequest()
                            true
                        } else {
                            false
                        }
                    }.focusRequester(sheetFocusRequester)
                    .focusable()
                    .imePadding()
                    .padding(start = spacing.l, top = spacing.s, end = spacing.l, bottom = spacing.l)
                    .testTag(BOTTOM_SHEET_TAG),
            content = content,
        )
    }
}
