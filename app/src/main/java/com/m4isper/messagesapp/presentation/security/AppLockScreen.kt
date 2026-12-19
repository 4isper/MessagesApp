package com.m4isper.messagesapp.presentation.security

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.security.PIN_LENGTH
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.domain.security.isValidPin

/** Экран блокировки приложения: PIN из 4 цифр до показа списка диалогов. */
@Composable
fun AppLockScreen(
    pinHash: String,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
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
            OutlinedTextField(
                value = pin,
                onValueChange = { value ->
                    pin = value.filter(Char::isDigit).take(PIN_LENGTH)
                    wrong = false
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp).testTag("app_lock_pin"),
            )
            if (wrong) {
                Text(
                    text = stringResource(R.string.app_lock_wrong_pin),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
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
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter(Char::isDigit).take(PIN_LENGTH)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}
