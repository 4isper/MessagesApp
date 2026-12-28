package com.m4isper.messagesapp.presentation.common.permissions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import com.m4isper.messagesapp.ui.theme.PillShape

internal const val PERMISSION_GATE_ALLOW_TAG = "permission_gate_allow"
internal const val PERMISSION_GATE_SETTINGS_TAG = "permission_gate_open_settings"
internal const val PERMISSION_GATE_HELP_TAG = "permission_gate_help"

/**
 * Заглушка первого запуска: объясняет, зачем нужны SMS-разрешения, и при установке не из
 * доверенного магазина на Android 13+ показывает шаги «Разрешить ограниченные настройки».
 */
@Composable
internal fun PermissionGate(
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    showRestrictedSettingsHelp: Boolean = false,
) {
    val spacing = LocalSpacing.current
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.xl),
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(spacing.xxl),
            )
            Spacer(modifier = Modifier.height(spacing.m))
            Text(
                text = stringResource(R.string.permission_rationale),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            if (showRestrictedSettingsHelp) {
                Spacer(modifier = Modifier.height(spacing.l))
                RestrictedSettingsHelp()
            }
            Spacer(modifier = Modifier.height(spacing.xl))
            Button(
                onClick = onAllow,
                shape = PillShape,
                modifier = Modifier.testTag(PERMISSION_GATE_ALLOW_TAG),
            ) {
                Text(stringResource(R.string.permission_allow))
            }
            Spacer(modifier = Modifier.height(spacing.xs))
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag(PERMISSION_GATE_SETTINGS_TAG),
            ) {
                Text(stringResource(R.string.permission_open_settings))
            }
        }
    }
}

/** Карточка с шагами снятия системного запрета на SMS для приложений не из магазина. */
@Composable
private fun RestrictedSettingsHelp(modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current
    Surface(
        modifier = modifier.fillMaxWidth().testTag(PERMISSION_GATE_HELP_TAG),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            Text(
                text = stringResource(R.string.permission_restricted_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.permission_restricted_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.permission_restricted_step_open),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.permission_restricted_step_menu),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.permission_restricted_step_confirm),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.permission_restricted_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
