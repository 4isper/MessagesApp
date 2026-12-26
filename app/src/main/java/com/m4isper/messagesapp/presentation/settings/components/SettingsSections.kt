package com.m4isper.messagesapp.presentation.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.m4isper.messagesapp.presentation.settings.SettingsSectionSpec
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Рисует каталог настроек: карточки-секции и строки. Условные строки остаются в
 * композиции с [AnimatedVisibility], чтобы раскрытие и сворачивание не прыгало.
 */
@Composable
internal fun SettingsSections(
    sections: List<SettingsSectionSpec>,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    val spacing = LocalSpacing.current
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = spacing.s),
    ) {
        sections.forEach { section ->
            if (section.rows.isNotEmpty()) {
                SettingsSection(title = section.title) {
                    section.rows.forEach { row ->
                        key(row.key) {
                            if (animate) {
                                AnimatedVisibility(
                                    visible = row.visible,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    row.render()
                                }
                            } else if (row.visible) {
                                row.render()
                            }
                        }
                    }
                }
            }
        }
    }
}
