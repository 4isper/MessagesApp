package com.m4isper.messagesapp.presentation.security

import androidx.annotation.StringRes
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Companion.biometricRequest
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.security.PIN_LENGTH
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.domain.security.isValidPin

/** Ввод PIN: только цифры и не длиннее [PIN_LENGTH]. */
private val PinInputTransformation =
    InputTransformation {
        val digits = asCharSequence().filter(Char::isDigit).take(PIN_LENGTH)
        if (digits.length != length) replace(0, length, digits)
    }

/** Экран блокировки приложения: PIN из 4 цифр до показа списка диалогов. */
@Composable
fun AppLockScreen(
    pinHash: String,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    biometricsEnabled: Boolean = false,
) {
    val pinState = rememberTextFieldState()
    val pin = pinState.text.toString()
    var wrong by remember { mutableStateOf(false) }
    LaunchedEffect(pinState) {
        snapshotFlow { pinState.text.toString() }.collect { wrong = false }
    }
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
            if (result.isSuccess()) onUnlocked()
            // Отмена или «Ввести PIN» оставляют пользователя на поле PIN.
        }
    val showBiometricPrompt: () -> Unit = { biometricLauncher.launch(request) }
    if (biometricActive) {
        // При входе в блокировку и при возврате из фона системный промпт показывается сам;
        // кнопка ниже повторяет его, если пользователь выбрал ввод PIN.
        LifecycleResumeEffect(biometricActive) {
            showBiometricPrompt()
            onPauseOrDispose { }
        }
    }
    val pinDescription = stringResource(R.string.app_lock_subtitle)
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp).testTag("app_lock_screen"),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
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
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                text = stringResource(R.string.app_lock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            OutlinedSecureTextField(
                state = pinState,
                inputTransformation = PinInputTransformation,
                textObfuscationMode = TextObfuscationMode.Hidden,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = MaterialTheme.shapes.medium,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp)
                        // Поле без подписи: TalkBack должен знать, что это ввод PIN.
                        .semantics { contentDescription = pinDescription }
                        .testTag("app_lock_pin"),
            )
            if (wrong) {
                Text(
                    text = stringResource(R.string.app_lock_wrong_pin),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    // Ошибка появляется после ввода: TalkBack объявляет её сам.
                    modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Button(
                onClick = {
                    if (isValidPin(pin) && hashPin(pin) == pinHash) onUnlocked() else wrong = true
                },
                enabled = pin.length == PIN_LENGTH,
                modifier = Modifier.padding(top = 16.dp).testTag("app_lock_unlock"),
            ) {
                Text(stringResource(R.string.app_lock_unlock))
            }
            if (biometricActive) {
                OutlinedButton(
                    onClick = showBiometricPrompt,
                    modifier = Modifier.padding(top = 8.dp).testTag("app_lock_biometrics"),
                ) {
                    Text(stringResource(R.string.app_lock_biometrics))
                }
            }
        }
    }
}

/** Диалог настройки защиты: включение с выбором PIN или отключение по текущему PIN. */
@Composable
fun AppLockDialog(
    enabled: Boolean,
    pinHash: String,
    onEnable: (String) -> Unit,
    onDisable: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var current by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_lock_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (enabled) {
                    PinField(
                        value = current,
                        onValueChange = {
                            current = it
                            error = null
                        },
                        label = stringResource(R.string.app_lock_disable_hint),
                        tag = "app_lock_current_pin",
                    )
                } else {
                    PinField(
                        value = pin,
                        onValueChange = {
                            pin = it
                            error = null
                        },
                        label = stringResource(R.string.app_lock_set_hint),
                        tag = "app_lock_new_pin",
                    )
                    PinField(
                        value = confirm,
                        onValueChange = {
                            confirm = it
                            error = null
                        },
                        label = stringResource(R.string.app_lock_confirm_hint),
                        tag = "app_lock_confirm_pin",
                    )
                }
                error?.let { message ->
                    Text(
                        text = stringResource(message),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (enabled) {
                        if (hashPin(current) == pinHash) {
                            onDisable()
                            onDismiss()
                        } else {
                            error = R.string.app_lock_wrong_pin
                        }
                    } else {
                        error = validateNewPin(pin, confirm)
                        if (error == null) {
                            onEnable(pin)
                            onDismiss()
                        }
                    }
                },
                enabled =
                    if (enabled) {
                        current.length == PIN_LENGTH
                    } else {
                        pin.length == PIN_LENGTH &&
                            confirm.length == PIN_LENGTH
                    },
                modifier = Modifier.testTag("app_lock_confirm"),
            ) {
                Text(stringResource(if (enabled) R.string.app_lock_disable else R.string.app_lock_enable))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** Диалог смены PIN при включённой блокировке: текущий PIN и новый с подтверждением. */
@Composable
fun ChangePinDialog(
    pinHash: String,
    onChange: (currentPin: String, newPin: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_lock_change_pin)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinField(
                    value = current,
                    onValueChange = {
                        current = it
                        error = null
                    },
                    label = stringResource(R.string.app_lock_current_hint),
                    tag = "app_lock_current_pin",
                )
                PinField(
                    value = pin,
                    onValueChange = {
                        pin = it
                        error = null
                    },
                    label = stringResource(R.string.app_lock_set_hint),
                    tag = "app_lock_new_pin",
                )
                PinField(
                    value = confirm,
                    onValueChange = {
                        confirm = it
                        error = null
                    },
                    label = stringResource(R.string.app_lock_confirm_hint),
                    tag = "app_lock_confirm_pin",
                )
                error?.let { message ->
                    Text(
                        text = stringResource(message),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val validation =
                        if (hashPin(current) != pinHash) {
                            R.string.app_lock_wrong_pin
                        } else {
                            validateNewPin(pin, confirm)
                        }
                    if (validation == null) {
                        onChange(current, pin)
                        onDismiss()
                    } else {
                        error = validation
                    }
                },
                enabled = current.length == PIN_LENGTH && pin.length == PIN_LENGTH && confirm.length == PIN_LENGTH,
                modifier = Modifier.testTag("app_lock_change_confirm"),
            ) {
                Text(stringResource(R.string.app_lock_change_pin))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@StringRes
private fun validateNewPin(
    pin: String,
    confirm: String,
): Int? =
    when {
        !isValidPin(pin) -> R.string.app_lock_pin_length
        pin != confirm -> R.string.app_lock_pin_mismatch
        else -> null
    }

@Composable
private fun PinField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    tag: String,
) {
    val state = rememberTextFieldState(initialText = value)
    val latestValue = rememberUpdatedState(value)
    val latestOnValueChange = rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != latestValue.value) latestOnValueChange.value(text)
        }
    }
    OutlinedSecureTextField(
        state = state,
        inputTransformation = PinInputTransformation,
        textObfuscationMode = TextObfuscationMode.Hidden,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}
