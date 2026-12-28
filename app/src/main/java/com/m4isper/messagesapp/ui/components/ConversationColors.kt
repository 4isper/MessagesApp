package com.m4isper.messagesapp.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Пары «фон аватара — цвет инициала» для локальных цветов чатов. */
internal val customChatColors: List<Pair<Color, Color>> =
    listOf(
        Color(0xFFB2DFDB) to Color(0xFF003733),
        Color(0xFFFFE0B2) to Color(0xFF4A2800),
        Color(0xFFBBDEFB) to Color(0xFF0D3C61),
        Color(0xFFD1C4E9) to Color(0xFF2E1A47),
        Color(0xFFC8E6C9) to Color(0xFF1B3A1D),
        Color(0xFFF8BBD0) to Color(0xFF4A0E2A),
        Color(0xFFFFCCBC) to Color(0xFF5A1E0A),
        Color(0xFFCFD8DC) to Color(0xFF263238),
    )

/** Цвета аватара с учётом локального выбора цвета; без выбора — фирменный контейнер. */
@Composable
internal fun chatAvatarColors(colorIndex: Int?): Pair<Color, Color> =
    colorIndex
        ?.let(customChatColors::getOrNull)
        ?: (MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer)
