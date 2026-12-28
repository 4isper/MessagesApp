package com.m4isper.messagesapp.presentation.security

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Диаметр точки индикатора ввода. */
private val DOT_SIZE = 14.dp

/** Размер клавиши пада: крупные тач-таргеты — смысл пада. */
private val PAD_KEY_SIZE = 72.dp

/** Прозрачность содержимого неактивной клавиши: пад в блокировке не молчит. */
private const val DISABLED_CONTENT_ALPHA = 0.38f

/** Ряды цифр пада: три строки по три, ноль — в нижнем ряду. */
private val PAD_DIGIT_ROWS = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))

/**
 * Точки введённых цифр: фиксированная цель [target] с пустыми местами.
 * Для TalkBack вся строка — одно состояние «N из M цифр», без озвучивания
 * каждой точки по отдельности.
 */
@Composable
internal fun LockPinDots(
    entered: Int,
    target: Int,
) {
    val spacing = LocalSpacing.current
    val stateText = stringResource(R.string.app_lock_dots_state, entered, target)
    val filledColor = MaterialTheme.colorScheme.onSurface
    val emptyColor = MaterialTheme.colorScheme.outline
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
        modifier =
            Modifier
                .padding(top = spacing.s)
                .semantics(mergeDescendants = true) { stateDescription = stateText }
                .testTag("app_lock_dots"),
    ) {
        repeat(target) { index ->
            Box(
                modifier =
                    Modifier
                        .size(DOT_SIZE)
                        .clip(CircleShape)
                        .background(if (index < entered) filledColor else emptyColor),
            )
        }
    }
}

/**
 * Цифровой пад: 1–9, ведущий слот (биометрия или подтверждение), ноль, backspace.
 * Заменяет системную клавиатуру, чтобы ввод PIN был одинаковым на любом размере экрана.
 */
@Composable
internal fun LockPinPad(
    enabled: Boolean,
    onDigit: (Int) -> Unit,
    onBackspace: () -> Unit,
    onBiometricRetry: (() -> Unit)?,
    onConfirmEntry: (() -> Unit)? = null,
    confirmEntryEnabled: Boolean = true,
) {
    val spacing = LocalSpacing.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        // Один и тот же шаг по обеим осям: строки и колонки читаются как сетка,
        // а нижний ряд не отрывается от остальных.
        verticalArrangement = Arrangement.spacedBy(spacing.l),
        // Пад занимает всю ширину и центрирует ряды сам: иначе он липнет
        // к левому краю листа и оставляет пустоту справа на широком экране.
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = spacing.l),
    ) {
        PAD_DIGIT_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.l)) {
                row.forEach { digit ->
                    PadKey(
                        onClick = { onDigit(digit) },
                        enabled = enabled,
                        testTag = "app_lock_key_$digit",
                        modifier = Modifier.size(PAD_KEY_SIZE),
                    ) {
                        Text(text = digit.toString(), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.l)) {
            when {
                onBiometricRetry != null ->
                    PadKey(
                        onClick = onBiometricRetry,
                        enabled = true,
                        testTag = "app_lock_biometrics_retry",
                        modifier = Modifier.size(PAD_KEY_SIZE),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = stringResource(R.string.app_lock_retry_biometrics),
                        )
                    }
                onConfirmEntry != null ->
                    PadKey(
                        onClick = onConfirmEntry,
                        enabled = confirmEntryEnabled,
                        testTag = "app_lock_setup_next",
                        modifier = Modifier.size(PAD_KEY_SIZE),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.app_lock_setup_next),
                        )
                    }
                else -> Box(modifier = Modifier.size(PAD_KEY_SIZE))
            }
            PadKey(
                onClick = { onDigit(0) },
                enabled = enabled,
                testTag = "app_lock_key_0",
                modifier = Modifier.size(PAD_KEY_SIZE),
            ) {
                Text(text = "0", style = MaterialTheme.typography.titleLarge)
            }
            PadKey(
                onClick = onBackspace,
                enabled = enabled,
                testTag = "app_lock_key_delete",
                modifier = Modifier.size(PAD_KEY_SIZE),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = stringResource(R.string.app_lock_key_delete),
                )
            }
        }
    }
}

/** Круглая клавиша пада: одинаковая форма и поверхность для цифр и служебных клавиш. */
@Composable
private fun PadKey(
    onClick: () -> Unit,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Surface не гасит содержимое при enabled = false, поэтому приглушаем сами:
    // во время блокировки пад должен выглядеть недоступным, а не «сломанным».
    val alpha = if (enabled) 1f else DISABLED_CONTENT_ALPHA
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
        border =
            BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha),
            ),
        modifier = modifier.testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
