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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Круглый аватар диалога в стиле экосистемы: фото контакта поверх инициала.
 * Если фото нет или оно не загрузилось — виден один инициал на `primaryContainer`.
 * Групповой чат помечается иконкой группы в том же тональном круге.
 */
@Composable
fun ConversationAvatar(
    conversation: ConversationSummary,
    modifier: Modifier = Modifier,
    size: Dp = LocalSpacing.current.avatarList,
) {
    val primary = conversation.primary
    Box(
        modifier =
            modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                // Инициал/фото — украшение: TalkBack не должен читать последнюю цифру
                // номера перед самим номером в строке диалога.
                .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        when {
            conversation.isGroup -> {
                Icon(
                    imageVector = Icons.Filled.Group,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(size / 2),
                )
            }

            primary?.photoUri != null -> {
                val context = LocalContext.current
                val request =
                    remember(primary.photoUri, context) {
                        ImageRequest
                            .Builder(context)
                            .data(primary.photoUri)
                            .crossfade(true)
                            .build()
                    }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            }

            else -> {
                Text(
                    text = avatarInitial(primary?.label.orEmpty()),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * Один инициал в стиле «Контактов»: первая буква имени. Для номера без имени
 * буквы нет, поэтому берём последнюю цифру — она различает собеседников лучше плюса.
 */
internal fun avatarInitial(label: String): String {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return "?"
    val looksLikePhone = trimmed.startsWith("+") || trimmed.first().isDigit()
    return if (looksLikePhone) {
        trimmed.filter(Char::isDigit).takeLast(PHONE_TAIL_DIGITS).ifEmpty { "?" }
    } else {
        trimmed.first().uppercaseChar().toString()
    }
}

private const val PHONE_TAIL_DIGITS = 1
