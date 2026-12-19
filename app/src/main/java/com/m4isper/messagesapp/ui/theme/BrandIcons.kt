package com.m4isper.messagesapp.ui.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Иконки действий экосистемы: стандартные Material-иконки в цветах текущей схемы.
 * Цвета берутся из [MaterialTheme.colorScheme], поэтому иконки подчиняются
 * светлой/тёмной теме и динамическим цветам.
 *
 * Правила использования:
 * - Основные действия (звонок, активное действие строки) — colorScheme.primary
 * - Вторичные/акцентные действия (сообщение, настройки) — colorScheme.onSurfaceVariant
 * - Декоративные иконки (поиск) — colorScheme.onSurfaceVariant
 * - Размер иконок: 24 dp (кроме мелких кнопок действий — 20 dp)
 */
object BrandIcons {
    val Call = Icons.Filled.Call
    val Message = Icons.AutoMirrored.Filled.Message
    val Group = Icons.Filled.Group
    val Settings = Icons.Filled.Settings
    val Search = Icons.Filled.Search
}

/**
 * Иконка действия в цвете текущей схемы.
 * [color] — цвет иконки (по умолчанию colorScheme.primary).
 * [enabled] — если false, иконка окрашивается в выключенный оттенок onSurfaceVariant.
 */
@Composable
fun BrandIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    size: Dp = 24.dp,
) {
    val disabledTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    val tint = if (enabled) color else disabledTint
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}
