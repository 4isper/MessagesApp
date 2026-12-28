package com.m4isper.messagesapp.presentation.storage

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AutoBackupRestoreOutcome
import com.m4isper.messagesapp.domain.model.AutoBackupState
import com.m4isper.messagesapp.domain.model.AutoBackupStatus
import com.m4isper.messagesapp.domain.model.PhotoCompressionResult
import com.m4isper.messagesapp.domain.model.StorageUsage
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.presentation.settings.ImportPasswordDialog
import com.m4isper.messagesapp.presentation.settings.components.SettingsActionRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsInfo
import com.m4isper.messagesapp.presentation.settings.components.SettingsSection
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import java.time.ZoneId

/** Экран «Хранилище»: занятое место, разбивка по чатам и очистка вложений или всех сообщений. */
@Composable
fun StorageScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: StorageViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmAttachments by remember { mutableStateOf(false) }
    var confirmCompress by remember { mutableStateOf(false) }
    var confirmAll by remember { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("storage_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.storage_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "storage_back",
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("storage_list"),
                contentPadding = PaddingValues(vertical = spacing.s),
            ) {
                item { StorageSummaryCard(usage = uiState.usage) }
                item { BackupHealthCard(status = uiState.backup) }
                item {
                    BackupHistorySection(
                        history = uiState.history,
                        onRestore = { password, fileName ->
                            viewModel.restoreLatest(password = password, fileName = fileName)
                        },
                    )
                }
                item {
                    SettingsSection(title = stringResource(R.string.storage_actions_title)) {
                        RestoreBackupRow(viewModel = viewModel)
                        if (uiState.usage.photoCount > 0) {
                            SettingsActionRow(
                                icon = Icons.Filled.Image,
                                title = stringResource(R.string.storage_compress_title),
                                subtitle =
                                    stringResource(
                                        R.string.storage_compress_summary,
                                        uiState.usage.photoCount,
                                        formatStorageSize(uiState.usage.photoBytes),
                                    ),
                                onClick = { confirmCompress = true },
                                testTag = "storage_compress_photos",
                            )
                        }
                        SettingsActionRow(
                            icon = Icons.Filled.DeleteSweep,
                            title = stringResource(R.string.storage_delete_attachments_title),
                            subtitle = stringResource(R.string.storage_delete_attachments_summary),
                            onClick = { confirmAttachments = true },
                            testTag = "storage_delete_attachments",
                        )
                        SettingsActionRow(
                            icon = Icons.Filled.DeleteForever,
                            title = stringResource(R.string.storage_delete_all_title),
                            subtitle = stringResource(R.string.storage_delete_all_summary),
                            onClick = { confirmAll = true },
                            testTag = "storage_delete_all",
                        )
                    }
                }
                item {
                    SettingsSection(title = stringResource(R.string.storage_chats_title)) {
                        if (uiState.chats.isEmpty()) {
                            SettingsInfo(label = stringResource(R.string.storage_empty), testTag = "storage_empty")
                        } else {
                            Column(modifier = Modifier.testTag("storage_chats")) {
                                uiState.chats.forEach { chat -> StorageChatItem(chat) }
                            }
                        }
                    }
                }
            }
        }
    }

    CompressPhotosConfirmDialog(
        visible = confirmCompress,
        onDismiss = { confirmCompress = false },
        viewModel = viewModel,
    )
    if (confirmAttachments) {
        ConfirmDialog(
            title = stringResource(R.string.storage_delete_attachments_confirm_title),
            text = stringResource(R.string.storage_delete_attachments_confirm_text),
            confirmLabel = stringResource(R.string.storage_delete_action),
            onConfirm = {
                confirmAttachments = false
                scope.launch {
                    val ok = viewModel.deleteAttachments()
                    val message = if (ok) R.string.storage_done else R.string.storage_delete_failed
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { confirmAttachments = false },
            confirmTestTag = "storage_delete_attachments_confirm",
            dismissTestTag = "storage_delete_attachments_cancel",
        )
    }
    if (confirmAll) {
        ConfirmDialog(
            title = stringResource(R.string.storage_delete_all_confirm_title),
            text = stringResource(R.string.storage_delete_all_confirm_text),
            confirmLabel = stringResource(R.string.storage_delete_action),
            onConfirm = {
                confirmAll = false
                scope.launch {
                    val ok = viewModel.deleteAll()
                    val message = if (ok) R.string.storage_done else R.string.storage_delete_failed
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { confirmAll = false },
            confirmTestTag = "storage_delete_all_confirm",
            dismissTestTag = "storage_delete_all_cancel",
        )
    }
}

@Composable
private fun CompressPhotosConfirmDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    viewModel: StorageViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var compressResult by remember { mutableStateOf<PhotoCompressionResult?>(null) }
    val compressMessage =
        compressResult?.let { result ->
            when {
                result.compressed > 0 ->
                    stringResource(
                        R.string.storage_compress_done,
                        result.compressed,
                        formatStorageSize(result.savedBytes),
                    )
                result.failed > 0 -> stringResource(R.string.storage_compress_failed)
                else -> stringResource(R.string.storage_compress_nothing)
            }
        }
    LaunchedEffect(compressResult) {
        val message = compressMessage ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        compressResult = null
    }
    if (visible) {
        ConfirmDialog(
            title = stringResource(R.string.storage_compress_confirm_title),
            text = stringResource(R.string.storage_compress_confirm_text),
            confirmLabel = stringResource(R.string.storage_compress_action),
            onConfirm = {
                onDismiss()
                scope.launch { compressResult = viewModel.compressPhotos() }
            },
            onDismiss = onDismiss,
            confirmTestTag = "storage_compress_confirm",
            dismissTestTag = "storage_compress_cancel",
        )
    }
}

@Composable
private fun RestoreBackupRow(viewModel: StorageViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var outcome by remember { mutableStateOf<AutoBackupRestoreOutcome?>(null) }
    var passwordDialog by remember { mutableStateOf(false) }
    var wrongPassword by remember { mutableStateOf(false) }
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

    SettingsActionRow(
        icon = Icons.Filled.SettingsBackupRestore,
        title = stringResource(R.string.storage_restore_latest_title),
        subtitle = stringResource(R.string.storage_restore_latest_summary),
        onClick = { scope.launch { outcome = viewModel.restoreLatest() } },
        testTag = "storage_restore_latest",
    )
    if (passwordDialog) {
        ImportPasswordDialog(
            wrongPassword = wrongPassword,
            onUnlock = { password -> scope.launch { outcome = viewModel.restoreLatest(password) } },
            onDismiss = {
                passwordDialog = false
                wrongPassword = false
            },
        )
    }
}

@Composable
private fun StorageSummaryCard(usage: StorageUsage) {
    val spacing = LocalSpacing.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("storage_summary"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.m),
            verticalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            SummaryLine(
                label = stringResource(R.string.storage_summary_messages),
                value =
                    stringResource(
                        R.string.storage_summary_messages_value,
                        usage.messageCount,
                        usage.smsCount,
                        usage.mmsCount,
                    ),
                valueTag = "storage_summary_messages",
            )
            SummaryLine(
                label = stringResource(R.string.storage_summary_attachments),
                value =
                    stringResource(
                        R.string.storage_summary_attachments_value,
                        usage.attachmentCount,
                        formatStorageSize(usage.attachmentBytes),
                    ),
                valueTag = "storage_summary_attachments",
            )
        }
    }
}

@Composable
private fun BackupHealthCard(status: AutoBackupStatus) {
    val spacing = LocalSpacing.current
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val timePattern = rememberTimePattern()

    fun date(millis: Long): String = formatMessageDateTime(millis, zone, locale, timePattern)
    val failed = status.state == AutoBackupState.FAILED
    val overdue = status.state == AutoBackupState.OVERDUE
    val statusText = backupStatusText(status, ::date)
    val detailText = backupDetailText(status.state)
    val accent =
        when {
            failed || overdue -> MaterialTheme.colorScheme.error
            status.state == AutoBackupState.OK -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("storage_backup_health"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.m),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Backup,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.padding(end = spacing.s),
                )
                Text(
                    text = stringResource(R.string.settings_auto_backup_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyLarge,
                color = if (failed || overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("storage_backup_status"),
            )
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("storage_backup_detail"),
            )
        }
    }
}

@Composable
private fun backupStatusText(
    status: AutoBackupStatus,
    date: (Long) -> String,
): String =
    when (status.state) {
        AutoBackupState.OFF -> stringResource(R.string.storage_backup_off)
        AutoBackupState.NEVER -> stringResource(R.string.storage_backup_never)
        AutoBackupState.FAILED -> stringResource(R.string.storage_backup_failed, date(status.lastFailedAtMillis))
        AutoBackupState.OVERDUE ->
            stringResource(R.string.storage_backup_overdue, date(status.lastSuccessAtMillis))
        AutoBackupState.OK ->
            if (status.lastBytes > 0L) {
                stringResource(
                    R.string.storage_backup_ok,
                    date(status.lastSuccessAtMillis),
                    formatStorageSize(status.lastBytes),
                )
            } else {
                stringResource(R.string.storage_backup_last, date(status.lastSuccessAtMillis))
            }
    }

@Composable
private fun backupDetailText(state: AutoBackupState): String =
    when (state) {
        AutoBackupState.OFF -> stringResource(R.string.storage_backup_off_detail)
        AutoBackupState.NEVER -> stringResource(R.string.storage_backup_never_detail)
        AutoBackupState.FAILED -> stringResource(R.string.storage_backup_failed_detail)
        AutoBackupState.OVERDUE -> stringResource(R.string.storage_backup_overdue_detail)
        AutoBackupState.OK -> stringResource(R.string.storage_backup_ok_detail)
    }

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    valueTag: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(valueTag),
        )
    }
}

@Composable
private fun StorageChatItem(chat: StorageChatRow) {
    val spacing = LocalSpacing.current
    val title = chat.title.ifBlank { stringResource(R.string.storage_chat_fallback, chat.threadId) }
    val subtitle =
        if (chat.attachmentBytes > 0L) {
            stringResource(
                R.string.storage_chat_messages_attachments,
                chat.messageCount,
                formatStorageSize(chat.attachmentBytes),
            )
        } else {
            stringResource(R.string.storage_chat_messages, chat.messageCount)
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.s)
                .testTag("storage_chat_${chat.threadId}"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (chat.photoCount > 0) {
                Text(
                    text =
                        stringResource(
                            R.string.storage_chat_photos,
                            chat.photoCount,
                            formatStorageSize(chat.photoBytes),
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("storage_chat_photos_${chat.threadId}"),
                )
            }
        }
    }
}
