package com.m4isper.messagesapp.presentation.storage

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import com.m4isper.messagesapp.domain.model.AutoBackupRestoreOutcome
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.presentation.settings.ImportPasswordDialog
import com.m4isper.messagesapp.presentation.settings.components.SettingsSection
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import kotlinx.coroutines.launch
import java.time.ZoneId

/** Последние автобэкапы: дата, размер или ошибка и восстановление из выбранной копии. */
@Composable
internal fun BackupHistorySection(
    history: List<AutoBackupRecord>,
    onRestore: suspend (password: String?, fileName: String) -> AutoBackupRestoreOutcome,
) {
    if (history.isEmpty()) return
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val timePattern = rememberTimePattern()
    var outcome by remember { mutableStateOf<AutoBackupRestoreOutcome?>(null) }
    var passwordDialog by remember { mutableStateOf(false) }
    var wrongPassword by remember { mutableStateOf(false) }
    var pendingFile by remember { mutableStateOf("") }
    val restoredMessage =
        (outcome as? AutoBackupRestoreOutcome.Restored)?.let { restored ->
            stringResource(R.string.storage_restore_done, restored.result.imported, restored.result.duplicates)
        }

    LaunchedEffect(outcome) {
        when (val result = outcome) {
            null -> Unit
            AutoBackupRestoreOutcome.NoBackup ->
                Toast.makeText(context, R.string.storage_restore_no_backup, Toast.LENGTH_SHORT).show()
            is AutoBackupRestoreOutcome.PasswordRequired -> {
                wrongPassword = false
                passwordDialog = true
            }
            is AutoBackupRestoreOutcome.WrongPassword -> {
                wrongPassword = true
                passwordDialog = true
            }
            is AutoBackupRestoreOutcome.Failed ->
                Toast.makeText(context, R.string.storage_restore_failed, Toast.LENGTH_SHORT).show()
            is AutoBackupRestoreOutcome.Restored -> {
                passwordDialog = false
                wrongPassword = false
                if (restoredMessage != null) {
                    Toast.makeText(context, restoredMessage, Toast.LENGTH_LONG).show()
                }
            }
        }
        outcome = null
    }

    SettingsSection(title = stringResource(R.string.storage_backup_history_title)) {
        Column(modifier = Modifier.padding(vertical = spacing.xs)) {
            history.forEach { record ->
                BackupHistoryRow(
                    record = record,
                    date = formatMessageDateTime(record.atMillis, zone, locale, timePattern),
                    onRestore = {
                        pendingFile = record.fileName
                        scope.launch { outcome = onRestore(null, record.fileName) }
                    },
                )
            }
        }
    }
    if (passwordDialog) {
        ImportPasswordDialog(
            wrongPassword = wrongPassword,
            onUnlock = { password ->
                val file = pendingFile
                scope.launch { outcome = onRestore(password, file) }
            },
            onDismiss = {
                passwordDialog = false
                wrongPassword = false
            },
        )
    }
}

@Composable
private fun BackupHistoryRow(
    record: AutoBackupRecord,
    date: String,
    onRestore: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.s)
                .testTag("backup_history_item"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Backup,
            contentDescription = null,
            tint =
                if (record.success) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            modifier = Modifier.padding(end = spacing.s),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = record.fileName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("backup_history_file"),
            )
            val suffix =
                if (record.success) {
                    formatStorageSize(record.bytes)
                } else {
                    stringResource(R.string.storage_backup_history_failed)
                }
            Text(
                text = "$date · $suffix",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("backup_history_detail"),
            )
        }
        if (record.success) {
            TextButton(
                onClick = onRestore,
                modifier = Modifier.testTag("backup_history_restore_${record.fileName}"),
            ) {
                Text(stringResource(R.string.storage_backup_history_restore))
            }
        }
    }
}
