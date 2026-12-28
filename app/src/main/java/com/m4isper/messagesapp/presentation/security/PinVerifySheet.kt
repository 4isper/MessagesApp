package com.m4isper.messagesapp.presentation.security

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.security.PIN_LENGTH
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Проверка текущего PIN перед сменой или отключением защиты: пад с точками,
 * неверный код очищает ввод и даёт виброотклик. Пад не приглушается на время
 * проверки: хэш короткого PIN считается мгновенно.
 */
@Composable
internal fun PinVerifySheet(
    title: String,
    pinHash: String,
    onVerified: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val haptic = LocalHapticFeedback.current
    val entry = remember { LockPinEntry() }

    val check: () -> Unit = {
        if (hashPin(entry.pin) == pinHash) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onVerified(entry.pin)
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            entry.fail()
        }
    }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("app_lock_verify_sheet"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
            LockPinDots(entered = entry.pin.length, target = PIN_LENGTH)
            if (entry.failed) {
                Text(
                    text = stringResource(R.string.app_lock_wrong_pin),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier =
                        Modifier
                            .padding(top = spacing.xs)
                            // Ошибка появляется динамически: озвучиваем её.
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("app_lock_verify_error"),
                )
            }
            Box(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
            ) {
                LockPinPad(
                    enabled = true,
                    onDigit = { digit ->
                        haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                        if (entry.append(digit)) check()
                    },
                    onBackspace = {
                        haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                        entry.delete()
                    },
                    onBiometricRetry = null,
                )
            }
        }
    }
}
