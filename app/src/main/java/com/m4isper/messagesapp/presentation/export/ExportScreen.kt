package com.m4isper.messagesapp.presentation.export

import android.content.Context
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.backup.TextExportOptions
import com.m4isper.messagesapp.domain.backup.encryptBackup
import com.m4isper.messagesapp.domain.model.ExportFormat
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.presentation.settings.ExportPasswordDialog
import com.m4isper.messagesapp.presentation.settings.components.SettingsInfo
import com.m4isper.messagesapp.presentation.settings.components.SettingsSection
import com.m4isper.messagesapp.presentation.settings.components.SettingsSwitch
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** Экспорт выбранных чатов в JSON приложения, XML SMS Backup & Restore или читаемый TXT. */
@Composable
fun ExportScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    initialThreadId: Long? = null,
    modifier: Modifier = Modifier,
    viewModel: ExportViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(initialThreadId) {
        if (initialThreadId != null) viewModel.selectOnly(setOf(initialThreadId))
    }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var pendingPassword by remember { mutableStateOf("") }
    var pendingSelection by remember { mutableStateOf<Set<Long>?>(null) }
    var pendingSettingsOnly by remember { mutableStateOf(false) }
    val textOptions = rememberTextExportOptions()

    val writeExport: (Uri?, ExportFormat) -> Unit = { uri, chosenFormat ->
        if (uri != null) {
            val password = pendingPassword
            val selected = pendingSelection
            val onlySettings = pendingSettingsOnly
            scope.launch {
                val written =
                    writeExportFile(
                        context = context,
                        viewModel = viewModel,
                        uri = uri,
                        selectedIds = selected,
                        format = chosenFormat,
                        password = password,
                        textOptions = textOptions,
                        settingsOnly = onlySettings,
                    )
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
            writeExport(uri, ExportFormat.JSON)
        }
    val xmlLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) { uri ->
            writeExport(uri, ExportFormat.SMS_BACKUP_XML)
        }
    val textLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            writeExport(uri, ExportFormat.TEXT)
        }
    val htmlLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
            writeExport(uri, ExportFormat.HTML)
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
                ExportFormatSection(format = uiState.format, onFormatChange = viewModel::setFormat)
                if (uiState.format == ExportFormat.JSON) {
                    SettingsSwitch(
                        icon = Icons.Filled.Tune,
                        label = stringResource(R.string.export_settings_only_title),
                        description = stringResource(R.string.export_settings_only_summary),
                        checked = uiState.settingsOnly,
                        onCheckedChange = viewModel::setSettingsOnly,
                        testTag = "export_settings_only",
                    )
                }
                if (!uiState.settingsOnly) {
                    ExportChatsSection(
                        uiState = uiState,
                        onToggleAll = viewModel::toggleAll,
                        onToggleThread = viewModel::toggleThread,
                        onQueryChange = viewModel::setQuery,
                    )
                }
                Button(
                    onClick = {
                        pendingSelection = uiState.selectedIds
                        pendingSettingsOnly = uiState.settingsOnly
                        when (uiState.format) {
                            ExportFormat.TEXT -> {
                                pendingPassword = ""
                                textLauncher.launch("messages-export.txt")
                            }
                            ExportFormat.HTML -> {
                                pendingPassword = ""
                                htmlLauncher.launch("messages-export.html")
                            }
                            else -> showPasswordDialog = true
                        }
                    },
                    enabled = uiState.settingsOnly || (uiState.conversations.isNotEmpty() && !uiState.selectionEmpty),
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
                pendingSettingsOnly = uiState.settingsOnly
                launchExport(
                    format = uiState.format,
                    launchJson = { jsonLauncher.launch("messages-backup.json") },
                    launchXml = { xmlLauncher.launch("messages-backup.xml") },
                    launchText = { textLauncher.launch("messages-export.txt") },
                    launchHtml = { htmlLauncher.launch("messages-export.html") },
                )
            },
            onDismiss = { showPasswordDialog = false },
        )
    }
}

@Suppress("LongParameterList") // Осознанно: запись файла получает состояние экрана экспорта одним вызовом.
private suspend fun writeExportFile(
    context: Context,
    viewModel: ExportViewModel,
    uri: Uri,
    selectedIds: Set<Long>?,
    format: ExportFormat,
    password: String,
    textOptions: TextExportOptions,
    settingsOnly: Boolean,
): Boolean =
    runCatching {
        val content = viewModel.buildContent(selectedIds, format, textOptions, settingsOnly)
        val payload =
            if (password.isNotEmpty() && format != ExportFormat.TEXT && format != ExportFormat.HTML) {
                encryptBackup(content, password)
            } else {
                content
            }
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
                true
            } ?: false
        }
    }.getOrDefault(false)

private fun launchExport(
    format: ExportFormat,
    launchJson: () -> Unit,
    launchXml: () -> Unit,
    launchText: () -> Unit,
    launchHtml: () -> Unit,
) {
    when (format) {
        ExportFormat.JSON -> launchJson()
        ExportFormat.SMS_BACKUP_XML -> launchXml()
        ExportFormat.TEXT -> launchText()
        ExportFormat.HTML -> launchHtml()
    }
}

@Composable
private fun ExportChatsSection(
    uiState: ExportUiState,
    onToggleAll: () -> Unit,
    onToggleThread: (Long) -> Unit,
    onQueryChange: (String) -> Unit,
) {
    val spacing = LocalSpacing.current
    SettingsSection(title = stringResource(R.string.export_chats_title)) {
        if (uiState.conversations.isEmpty()) {
            SettingsInfo(
                label = stringResource(R.string.export_chats_empty),
                testTag = "export_chats_empty",
            )
        } else {
            OutlinedTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.export_search_hint)) },
                leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.m, vertical = spacing.xs)
                        .testTag("export_search"),
            )
            ExportChatRow(
                title = stringResource(R.string.export_chats_all),
                checked = uiState.allSelected,
                onToggle = onToggleAll,
                testTag = "export_all_chats",
            )
            val visible = uiState.visibleConversations
            if (visible.isEmpty()) {
                SettingsInfo(
                    label = stringResource(R.string.export_search_empty),
                    testTag = "export_search_empty",
                )
            } else {
                visible.forEach { conversation ->
                    ExportChatRow(
                        title = conversation.title.ifBlank { conversation.primary?.address.orEmpty() },
                        checked = uiState.isSelected(conversation.threadId),
                        onToggle = { onToggleThread(conversation.threadId) },
                        testTag = "export_chat_${conversation.threadId}",
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberTextExportOptions(): TextExportOptions {
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val timePattern = rememberTimePattern()
    return TextExportOptions(
        header = stringResource(R.string.export_text_header),
        exportedAtLabel = stringResource(R.string.export_text_exported_at),
        outgoingLabel = stringResource(R.string.chat_reply_self),
        attachmentLabel = stringResource(R.string.chat_print_attachment_prefix),
        fallbackTitle = stringResource(R.string.conversation_unknown),
        noMessagesLabel = stringResource(R.string.export_text_no_messages),
        locale = locale,
        zone = zone,
        timePattern = timePattern,
    )
}

@Composable
private fun ExportFormatSection(
    format: ExportFormat,
    onFormatChange: (ExportFormat) -> Unit,
) {
    SettingsSection(title = stringResource(R.string.export_format_title)) {
        ExportFormatRow(
            label = stringResource(R.string.export_format_json),
            selected = format == ExportFormat.JSON,
            onClick = { onFormatChange(ExportFormat.JSON) },
            testTag = "export_format_json",
        )
        ExportFormatRow(
            label = stringResource(R.string.export_format_xml),
            selected = format == ExportFormat.SMS_BACKUP_XML,
            onClick = { onFormatChange(ExportFormat.SMS_BACKUP_XML) },
            testTag = "export_format_xml",
        )
        ExportFormatRow(
            label = stringResource(R.string.export_format_txt),
            selected = format == ExportFormat.TEXT,
            onClick = { onFormatChange(ExportFormat.TEXT) },
            testTag = "export_format_txt",
        )
        ExportFormatRow(
            label = stringResource(R.string.export_format_html),
            selected = format == ExportFormat.HTML,
            onClick = { onFormatChange(ExportFormat.HTML) },
            testTag = "export_format_html",
        )
        if (format == ExportFormat.TEXT) {
            SettingsInfo(
                label = stringResource(R.string.export_text_hint),
                testTag = "export_text_hint",
            )
        }
        if (format == ExportFormat.HTML) {
            SettingsInfo(
                label = stringResource(R.string.export_html_hint),
                testTag = "export_html_hint",
            )
        }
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
