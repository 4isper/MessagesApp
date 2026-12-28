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
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Установка PIN на том же паде, которым затем разблокируются: два шага —
 * придумать код и повторить его. На первом шаге код подтверждается клавишей
 * «Далее», повтор сверяется сам на последней цифре.
 */
@Composable
internal fun PinSetupSheet(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val haptic = LocalHapticFeedback.current
    val entry = remember { SetupPinEntry() }

    val tap: () -> Unit = { haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap) }
    val error: () -> Unit = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    val submitRepeat: () -> Unit = {
        if (entry.confirmPair()) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onConfirm(entry.first)
        } else {
            error()
        }
    }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("app_lock_setup_sheet"),
    ) {
        // Весь лист центрирован: заголовок, точки и пад стоят на одной оси,
        // а не липнут к левому краю широкого листа.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text =
                    stringResource(
                        if (entry.stage == SetupStage.FIRST) {
                            R.string.app_lock_set_hint
                        } else {
                            R.string.app_lock_confirm_hint
                        },
                    ),
                style = MaterialTheme.typography.titleLarge,
            )
            LockPinDots(entered = entry.pin.length, target = PIN_LENGTH)
            if (entry.mismatch) {
                Text(
                    text = stringResource(R.string.app_lock_pin_mismatch),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier =
                        Modifier
                            .padding(top = spacing.xs)
                            // Несовпадение появляется динамически: озвучиваем его.
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("app_lock_setup_error"),
                )
            }
            // Пад скроллится при нужде: на низком окне клавиши остаются доступны.
            Box(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
            ) {
                LockPinPad(
                    enabled = true,
                    onDigit = { digit ->
                        tap()
                        if (entry.append(digit)) submitRepeat()
                    },
                    onBackspace = {
                        tap()
                        entry.delete()
                    },
                    onBiometricRetry = null,
                    onConfirmEntry =
                        if (entry.stage == SetupStage.FIRST) {
                            {
                                if (entry.confirmEnabled) {
                                    tap()
                                    entry.confirmFirst()
                                } else {
                                    error()
                                }
                            }
                        } else {
                            null
                        },
                    confirmEntryEnabled = entry.confirmEnabled,
                )
            }
        }
    }
}
