package com.m4isper.messagesapp.presentation.export

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.backup.encryptBackup
import com.m4isper.messagesapp.domain.model.BackupFormat
import com.m4isper.messagesapp.presentation.settings.ExportPasswordDialog
import com.m4isper.messagesapp.presentation.settings.components.SettingsInfo
import com.m4isper.messagesapp.presentation.settings.components.SettingsSection
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Экспорт выбранных чатов в JSON приложения или XML SMS Backup & Restore. */
@Composable
fun ExportScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ExportViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showPasswordDialog by remember { mutableStateOf(false) }
    var pendingPassword by remember { mutableStateOf("") }
    var pendingSelection by remember { mutableStateOf<Set<Long>?>(null) }

    val writeExport: (Uri?, BackupFormat) -> Unit = { uri, chosenFormat ->
        if (uri != null) {
            val password = pendingPassword
            val selected = pendingSelection
            scope.launch {
                val written =
                    runCatching {
                        val content = viewModel.buildContent(selected, chosenFormat)
                        val payload = if (password.isNotEmpty()) encryptBackup(content, password) else content
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openOutputStream(uri)?.use { stream ->
                                stream.write(payload.toByteArray(Charsets.UTF_8))
                                true
                            } ?: false
                        }
                    }.getOrDefault(false)
                Toast
                    .makeText(
                        context,
                        if (written) R.string.export_success else R.string.export_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }
    }
    val jsonLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            writeExport(uri, BackupFormat.JSON)
        }
    val xmlLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) { uri ->
            writeExport(uri, BackupFormat.SMS_BACKUP_XML)
        }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("export_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.settings_export_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "export_back",
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = spacing.s),
            ) {
                SettingsSection(title = stringResource(R.string.export_format_title)) {
                    ExportFormatRow(
                        label = stringResource(R.string.export_format_json),
                        selected = uiState.format == BackupFormat.JSON,
                        onClick = { viewModel.setFormat(BackupFormat.JSON) },
                        testTag = "export_format_json",
                    )
                    ExportFormatRow(
                        label = stringResource(R.string.export_format_xml),
                        selected = uiState.format == BackupFormat.SMS_BACKUP_XML,
                        onClick = { viewModel.setFormat(BackupFormat.SMS_BACKUP_XML) },
                        testTag = "export_format_xml",
                    )
                }
                SettingsSection(title = stringResource(R.string.export_chats_title)) {
                    if (uiState.conversations.isEmpty()) {
                        SettingsInfo(
                            label = stringResource(R.string.export_chats_empty),
                            testTag = "export_chats_empty",
                        )
                    } else {
                        ExportChatRow(
                            title = stringResource(R.string.export_chats_all),
                            checked = uiState.allSelected,
                            onToggle = viewModel::toggleAll,
                            testTag = "export_all_chats",
                        )
                        uiState.conversations.forEach { conversation ->
                            ExportChatRow(
                                title = conversation.title.ifBlank { conversation.primary?.address.orEmpty() },
                                checked = uiState.isSelected(conversation.threadId),
                                onToggle = { viewModel.toggleThread(conversation.threadId) },
                                testTag = "export_chat_${conversation.threadId}",
                            )
                        }
                    }
                }
                Button(
                    onClick = { showPasswordDialog = true },
                    enabled = uiState.conversations.isNotEmpty() && !uiState.selectionEmpty,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.m, vertical = spacing.m)
                            .testTag("export_confirm"),
                ) {
                    Text(stringResource(R.string.export_action))
                }
            }
        }
    }

    if (showPasswordDialog) {
        ExportPasswordDialog(
            onExport = { password ->
                showPasswordDialog = false
                pendingPassword = password
                pendingSelection = uiState.selectedIds
                if (uiState.format == BackupFormat.SMS_BACKUP_XML) {
                    xmlLauncher.launch("messages-backup.xml")
                } else {
                    jsonLauncher.launch("messages-backup.json")
                }
            },
            onDismiss = { showPasswordDialog = false },
        )
    }
}

@Composable
private fun ExportFormatRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val spacing = LocalSpacing.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = spacing.xxl + spacing.xl)
                .padding(horizontal = spacing.m, vertical = spacing.xs),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = spacing.s),
        )
    }
}

@Composable
private fun ExportChatRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    val spacing = LocalSpacing.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
                .heightIn(min = spacing.xxl + spacing.xl)
                .padding(horizontal = spacing.m, vertical = spacing.xs),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = spacing.s),
        )
    }
}
