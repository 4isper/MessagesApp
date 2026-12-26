package com.m4isper.messagesapp.presentation.security

import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Companion.biometricRequest
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.security.PIN_LENGTH
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import kotlinx.coroutines.delay
import java.time.Duration

/**
 * Экран блокировки: точки введённых цифр и цифровой пад вместо системной
 * клавиатуры. Длина PIN известна ([PIN_LENGTH]), поэтому проверка идёт сама
 * на последней цифре; неверный код очищает ввод и даёт виброотклик, а серия
 * ошибок запирает пад на растущую паузу с обратным отсчётом. Когда биометрия
 * включена и доступна, системный промпт показывается сам, а ключ с отпечатком
 * в паде повторяет его.
 */
@Composable
fun AppLockScreen(
    pinHash: String,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    biometricsEnabled: Boolean = false,
    attempts: AppLockAttempts = rememberAppLockAttempts(),
) {
    val haptic = LocalHapticFeedback.current
    val entry = remember { LockPinEntry() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var remaining by remember { mutableStateOf(attempts.remaining()) }
    val locked = remaining > Duration.ZERO

    // Биометрия активна, только если она включена в настройках и доступна на устройстве.
    // Иначе — только пад.
    val context = LocalContext.current
    val biometricActive = biometricsEnabled && remember(context) { biometricsAvailable(context) }
    val promptTitle = stringResource(R.string.app_lock_title)
    val usePinText = stringResource(R.string.app_lock_use_pin)
    val request =
        remember(promptTitle, usePinText) {
            biometricRequest(
                title = promptTitle,
                AuthenticationRequest.Biometric.Fallback.CustomOption(text = usePinText),
            ) {}
        }
    val biometricLauncher =
        rememberAuthenticationLauncher { result ->
            if (result.isSuccess()) {
                attempts.registerSuccess()
                onUnlocked()
            }
            // Любой другой исход — отмена, ошибка или кнопка «Ввести PIN» —
            // оставляет пользователя на паде: он уже на экране.
        }
    val showBiometricPrompt: () -> Unit = { biometricLauncher.launch(request) }
    if (biometricActive) {
        // При входе в блокировку и при возврате из фона системный промпт показывается сам;
        // ключ в паде повторяет его, если пользователь выбрал ввод PIN.
        LifecycleResumeEffect(biometricActive) {
            showBiometricPrompt()
            onPauseOrDispose { }
        }
    }

    // Пад не использует системную клавиатуру: если замок открылся поверх поля
    // ввода (например, поиск в настройках), клавиатура не должна перекрывать цифры.
    LaunchedEffect(Unit) {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    // Обратный отсчёт блокировки: пока ждём, сообщаем, сколько осталось.
    LaunchedEffect(locked) {
        while (remaining > Duration.ZERO) {
            delay(COUNTDOWN_STEP_MILLIS)
            remaining = attempts.remaining()
        }
    }

    val check: () -> Unit = {
        if (hashPin(entry.pin) == pinHash) {
            attempts.registerSuccess()
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            entry.clear()
            onUnlocked()
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            attempts.registerFailure()
            entry.fail()
            remaining = attempts.remaining()
        }
    }
    val appendDigit: (Int) -> Unit = { digit ->
        haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        // Длина известна: проверка запускается на последней цифре.
        if (entry.append(digit)) check()
    }
    val deleteDigit: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        entry.delete()
    }

    LockScreenContent(
        entry = entry,
        locked = locked,
        remaining = remaining,
        onBiometricRetry = if (biometricActive) showBiometricPrompt else null,
        onDigit = appendDigit,
        onBackspace = deleteDigit,
        modifier = modifier,
    )
}

/** Содержимое замка: заголовок, точки, ошибка или пауза и пад. */
@Composable
private fun LockScreenContent(
    entry: LockPinEntry,
    locked: Boolean,
    remaining: Duration,
    onBiometricRetry: (() -> Unit)?,
    onDigit: (Int) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.xl)
                    .testTag("app_lock_screen"),
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = stringResource(R.string.app_lock_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = spacing.l),
            )
            Text(
                text = stringResource(R.string.app_lock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.s),
            )
            LockPinDots(entered = entry.pin.length, target = PIN_LENGTH)
            // Пока действует пауза, прошлая ошибка уже неактуальна: причина
            // отказа — сама пауза, и две красные строки подряд читаются как шум.
            if (entry.failed && !locked) {
                Text(
                    text = stringResource(R.string.app_lock_wrong_pin),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    // Ошибка появляется после ввода: TalkBack объявляет её сам.
                    modifier =
                        Modifier
                            .padding(top = spacing.xs)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("app_lock_error"),
                )
            }
            if (locked) {
                Text(
                    text = stringResource(R.string.app_lock_too_many_attempts, lockoutSecondsLeft(remaining)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier =
                        Modifier
                            .padding(top = spacing.xs)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("app_lock_attempts"),
                )
            }
            LockPinPad(
                enabled = !locked,
                onDigit = onDigit,
                onBackspace = onBackspace,
                onBiometricRetry = onBiometricRetry,
            )
        }
    }
}

/** Счётчик попыток один на процесс: общий для входа, закрытых чатов и их списка. */
@Composable
internal fun rememberAppLockAttempts(): AppLockAttempts {
    val appContext = LocalContext.current.applicationContext
    return remember(appContext) {
        (appContext as? MessagesApplication)?.appGraph?.appLockAttempts ?: AppLockAttempts()
    }
}
