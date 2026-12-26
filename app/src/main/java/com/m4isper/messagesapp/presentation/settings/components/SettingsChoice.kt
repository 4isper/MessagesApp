package com.m4isper.messagesapp.presentation.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Один вариант в листе выбора: значение, подпись и стабильный тег. */
data class SettingsChoice<T>(
    val value: T,
    val label: String,
    val testTag: String,
)

/** Секция настроек: карточка на `surfaceContainerLow` с заголовком-подписью. */
@Composable
fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val spacing = LocalSpacing.current
    Card(
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.s),
    ) {
        Column(modifier = Modifier.padding(vertical = spacing.s)) {
            if (title.isNotBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .padding(horizontal = spacing.m, vertical = spacing.xs)
                            .semantics { heading() },
                )
            }
            Column(modifier = Modifier.selectableGroup()) {
                content()
            }
        }
    }
}

/** Свёрнутая настройка: иконка, название и текущее значение; лист выбора — по нажатию. */
@Composable
fun SettingsChoiceRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
) {
    val spacing = LocalSpacing.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .alpha(if (enabled) ENABLED_ALPHA else DISABLED_ALPHA)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = spacing.xxl + spacing.xl)
                .padding(horizontal = spacing.m, vertical = spacing.xs),
    ) {
        SettingsLeadingIcon(icon)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.m),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // При крупном шрифте значению даём две строки: однострочный обрывок нечитаем.
                maxLines = if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("${testTag}_value"),
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Строка-действие: заголовок, необязательное пояснение и иконка перехода. */
@Composable
fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    testTag: String,
    subtitle: String? = null,
    trailingIcon: ImageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
    enabled: Boolean = true,
) {
    val spacing = LocalSpacing.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .alpha(if (enabled) ENABLED_ALPHA else DISABLED_ALPHA)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = spacing.xxl + spacing.xl)
                .padding(horizontal = spacing.m, vertical = spacing.xs),
    ) {
        SettingsLeadingIcon(icon)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.m),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("${testTag}_subtitle"),
                )
            }
        }
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Строка с переключателем: вся строка кликабельна, как и сам Switch. */
@Composable
fun SettingsSwitch(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    description: String? = null,
    enabled: Boolean = true,
) {
    val spacing = LocalSpacing.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .alpha(if (enabled) ENABLED_ALPHA else DISABLED_ALPHA)
                .toggleable(
                    enabled = enabled,
                    value = checked,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                // Та же высота, что у строк-переходов: иначе ритм карточки рвётся,
                // а цель нажатия у короткой строки опускается ниже 48dp.
                .heightIn(min = spacing.xxl + spacing.xl)
                .padding(horizontal = spacing.m, vertical = spacing.xs),
    ) {
        SettingsLeadingIcon(icon)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.m),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
            )
            description?.let { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
        )
    }
}

/** Подзаголовок внутри карточки: например, имя SIM перед её звуком и вибрацией. */
@Composable
fun SettingsSubheading(
    title: String,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = spacing.m, end = spacing.m, top = spacing.s, bottom = spacing.xs),
    )
}

/** Пояснение между строками: не действие и не настройка (например, почему строки неактивны). */
@Composable
fun SettingsNote(
    text: String,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = spacing.m, vertical = spacing.xs),
    )
}

/** Строка справочных данных: версия приложения и подобное. */
@Composable
fun SettingsInfo(
    label: String,
    testTag: String,
) {
    val spacing = LocalSpacing.current
    Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag(testTag),
    )
}

/** Лист выбора варианта: применяем и закрываем одним нажатием. */
@Composable
fun <T> SettingsChoiceSheet(
    title: String,
    options: List<SettingsChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("settings_choice_sheet"),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
        )
        Column(
            modifier =
                Modifier
                    .padding(top = spacing.s)
                    // Список должен прокручиваться, а не уезжать за экран.
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
        ) {
            options.forEach { option ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag(option.testTag)
                            .selectable(
                                selected = option.value == selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(option.value) },
                            ).heightIn(min = spacing.xxl + spacing.xl)
                            .padding(vertical = spacing.xs),
                ) {
                    RadioButton(
                        selected = option.value == selected,
                        onClick = null,
                    )
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = spacing.s),
                    )
                }
            }
        }
    }
}

/** Иконка строки настроек: тональный круг 40dp, как в «Контактах». */
@Composable
fun SettingsLeadingIcon(
    icon: ImageVector,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    val spacing = LocalSpacing.current
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(spacing.xxl + spacing.s)
                .clip(CircleShape)
                .background(containerColor),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Порог крупного шрифта: подписи строк настроек получают вторую строку. */
private const val LARGE_FONT_SCALE = 1.5f
private const val ENABLED_ALPHA = 1f
private const val DISABLED_ALPHA = 0.38f
