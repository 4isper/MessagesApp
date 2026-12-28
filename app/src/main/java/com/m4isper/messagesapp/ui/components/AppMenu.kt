package com.m4isper.messagesapp.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R

/** Размер ведущей иконки пункта: слот занимается даже без иконки, чтобы текст не съезжал. */
private val MenuIconSize = 24.dp

/**
 * Состояние выпадающего меню: один владелец `expanded` вместо локального `mutableStateOf`
 * в каждом экране. Открытие и закрытие — методами, чтобы вызывающий код не трогал флаг напрямую.
 */
@Stable
class AppMenuState internal constructor() {
    var expanded by mutableStateOf(false)
        private set

    fun open() {
        expanded = true
    }

    fun close() {
        expanded = false
    }
}

@Composable
fun rememberAppMenuState(): AppMenuState = remember { AppMenuState() }

/**
 * Общая оболочка меню: единые радиус и поверхность для всех выпадающих списков.
 *
 * Радиус — `shapes.medium`, как у карточек, полей и листов: это единственный рабочий радиус
 * приложения, и меню не должно заводить второй. Поверхность — `surfaceContainerHigh`:
 * по тональной иерархии это поднятая поверхность, та же, что у поискового поля.
 */
@Composable
fun AppMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        content = content,
    )
}

/**
 * Пункт меню. Слот ведущей иконки занят всегда — иначе текст пунктов без иконки начинается
 * левее остальных.
 *
 * [selected] помечает текущее значение: галочка справа и состояние для TalkBack.
 * [selectable] включает пункт-опцию (радиокнопку): роль и состояние объявляет
 * `SelectableDropdownMenuItem`, потому что обычный `DropdownMenuItem` внутри себя
 * всегда помечает узел как `selected = false`.
 */
@Composable
fun AppMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    selected: Boolean = false,
    selectable: Boolean = false,
) {
    val leadingIcon: @Composable () -> Unit = {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint =
                    when {
                        !enabled -> LocalContentColor.current
                        destructive -> MaterialTheme.colorScheme.error
                        iconTint != null -> iconTint
                        else -> LocalContentColor.current
                    },
            )
        } else {
            Spacer(modifier = Modifier.size(MenuIconSize))
        }
    }
    val trailingIcon: (@Composable () -> Unit)? =
        if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = LocalContentColor.current,
                )
            }
        } else {
            null
        }

    if (selectable) {
        SelectableDropdownMenuItem(
            selected = selected,
            onClick = onClick,
            text = { MenuItemText(text = text, enabled = enabled, destructive = destructive) },
            // Заливку выбранной строки убираем цветом (`Transparent`), а не формой: выбор помечает
            // галочка, а яркая «таблетка» secondaryContainer выбивалась из меню.
            shapes = MenuDefaults.itemShapes(),
            colors =
                MenuDefaults.selectableItemColors(
                    containerColor = Color.Transparent,
                    selectedContainerColor = Color.Transparent,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    leadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            modifier = modifier,
            leadingIcon = leadingIcon,
            trailingContent = trailingIcon,
            supportingText =
                subtitle?.let { supporting ->
                    { SupportingText(supporting) }
                },
            enabled = enabled,
        )
    } else {
        DropdownMenuItem(
            text = {
                // Цвет берём внутри слота: DropdownMenuItem подставляет сюда LocalContentColor
                // своего состояния, поэтому disabled-оттенок не приходится повторять вручную.
                if (subtitle == null) {
                    MenuItemText(text = text, enabled = enabled, destructive = destructive)
                } else {
                    Column {
                        MenuItemText(text = text, enabled = enabled, destructive = destructive)
                        SupportingText(subtitle)
                    }
                }
            },
            onClick = onClick,
            enabled = enabled,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            modifier = modifier,
        )
    }
}

@Composable
private fun MenuItemText(
    text: String,
    enabled: Boolean,
    destructive: Boolean,
) {
    val color =
        if (enabled && destructive) {
            MaterialTheme.colorScheme.error
        } else {
            LocalContentColor.current
        }
    Text(text = text, color = color)
}

@Composable
private fun SupportingText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Разделитель между смысловыми группами пунктов. */
@Composable
fun AppMenuDivider() {
    HorizontalDivider()
}

/**
 * Состояние «меню раскрыто» для кнопки-якоря: TalkBack проговаривает его вместе с подписью.
 */
@Composable
fun Modifier.menuAnchorSemantics(expanded: Boolean): Modifier {
    val stateText = stringResource(if (expanded) R.string.a11y_expanded else R.string.a11y_collapsed)
    return semantics { stateDescription = stateText }
}
