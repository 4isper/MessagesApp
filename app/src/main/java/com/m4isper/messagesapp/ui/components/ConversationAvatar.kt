package com.m4isper.messagesapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.ui.theme.LocalSpacing

private data class AvatarPalette(
    val container: Color,
    val content: Color,
)

/**
 * Круглый аватар диалога: фото контакта, инициалы или иконка группы.
 * Фон выбирается детерминированно по id ветки из трёх тональных ролей темы.
 */
@Composable
fun ConversationAvatar(
    conversation: ConversationSummary,
    modifier: Modifier = Modifier,
    size: Dp = LocalSpacing.current.avatarList,
) {
    val palette = avatarPalette(conversation.threadId)
    val primary = conversation.primary
    Box(
        modifier =
            modifier
                .size(size)
                .clip(CircleShape)
                .background(palette.container),
        contentAlignment = Alignment.Center,
    ) {
        when {
            conversation.isGroup -> {
                Icon(
                    imageVector = Icons.Filled.Group,
                    contentDescription = null,
                    tint = palette.content,
                    modifier = Modifier.size(size / 2),
                )
            }

            primary?.photoUri != null -> {
                val context = LocalContext.current
                AsyncImage(
                    model =
                        ImageRequest
                            .Builder(context)
                            .data(primary.photoUri)
                            .crossfade(true)
                            .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            }

            else -> {
                Text(
                    text = initialsOf(primary?.label.orEmpty()),
                    color = palette.content,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun avatarPalette(seed: Long): AvatarPalette {
    val colors = MaterialTheme.colorScheme
    return when ((seed and Long.MAX_VALUE) % PALETTE_COUNT) {
        0L -> AvatarPalette(colors.primaryContainer, colors.onPrimaryContainer)
        1L -> AvatarPalette(colors.secondaryContainer, colors.onSecondaryContainer)
        else -> AvatarPalette(colors.tertiaryContainer, colors.onTertiaryContainer)
    }
}

/** Инициалы для имени или последние две цифры для номера. */
internal fun initialsOf(label: String): String {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return "?"
    val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
    val looksLikePhone = trimmed.startsWith("+") || trimmed.first().isDigit()
    return when {
        looksLikePhone -> trimmed.filter(Char::isDigit).takeLast(PHONE_TAIL_DIGITS).ifEmpty { "?" }
        words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
        else -> words[0].take(NAME_INITIALS_LENGTH).uppercase()
    }
}

private const val PALETTE_COUNT = 3L
private const val PHONE_TAIL_DIGITS = 2
private const val NAME_INITIALS_LENGTH = 2
