package com.m4isper.messagesapp.presentation.conversations

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.permissions.hasCoreSmsPermissions
import com.m4isper.messagesapp.presentation.common.permissions.openAppSettings
import com.m4isper.messagesapp.presentation.common.permissions.smsPermissionsToRequest
import com.m4isper.messagesapp.presentation.common.sms.defaultSmsRoleIntent
import com.m4isper.messagesapp.presentation.common.sms.isDefaultSmsApp
import com.m4isper.messagesapp.presentation.conversations.components.ConversationList
import com.m4isper.messagesapp.presentation.conversations.components.DefaultSmsBanner
import com.m4isper.messagesapp.presentation.conversations.components.NewMessageDialog
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.LoadingState
import com.m4isper.messagesapp.ui.components.SearchField
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import com.m4isper.messagesapp.ui.theme.PillShape
import dev.zacsweers.metrox.viewmodel.metroViewModel

@Composable
fun ConversationsScreen(
    onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?) -> Unit,
    onNewChat: (address: String) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConversationsViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var hasPermissions by remember { mutableStateOf(hasCoreSmsPermissions(context)) }
    var isDefaultSms by remember { mutableStateOf(isDefaultSmsApp(context)) }
    var showNewMessageDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ConversationSummary?>(null) }
    var pendingBlock by remember { mutableStateOf<ConversationSummary?>(null) }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) {
            val granted = hasCoreSmsPermissions(context)
            hasPermissions = granted
            if (granted) viewModel.refresh()
        }
    val roleLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
        ) {
            isDefaultSms = isDefaultSmsApp(context)
            viewModel.refresh()
        }

    // Возврат из настроек или системного диалога роли: перечитываем только при изменениях.
    LifecycleResumeEffect(context) {
        val granted = hasCoreSmsPermissions(context)
        val defaultSms = isDefaultSmsApp(context)
        val permissionsChanged = granted != hasPermissions
        val roleChanged = defaultSms != isDefaultSms
        hasPermissions = granted
        isDefaultSms = defaultSms
        if (granted && (permissionsChanged || roleChanged)) viewModel.refresh()
        onPauseOrDispose { /* no-op */ }
    }

    ConversationsEventEffect(
        event = uiState.event,
        snackbarHostState = snackbarHostState,
        onEventHandled = viewModel::onEventHandled,
    )

    if (!hasPermissions) {
        PermissionGate(
            modifier = modifier,
            onAllow = { permissionLauncher.launch(smsPermissionsToRequest()) },
            onOpenSettings = { context.openAppSettings() },
        )
        return
    }

    ConversationsScaffold(
        uiState = uiState,
        isDefaultSms = isDefaultSms,
        snackbarHostState = snackbarHostState,
        onQueryChange = viewModel::onQueryChange,
        onRetry = viewModel::refresh,
        onOpenChat = onOpenChat,
        onNewMessageClick = { showNewMessageDialog = true },
        onSetDefault = { defaultSmsRoleIntent(context)?.let(roleLauncher::launch) },
        onDeleteRequest = { pendingDelete = it },
        onArchiveRequest = { viewModel.archiveConversation(it.threadId) },
        onBlockRequest = { pendingBlock = it },
        onOpenArchive = onOpenArchive,
        onOpenBlocked = onOpenBlocked,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )

    if (showNewMessageDialog) {
        NewMessageDialog(
            onDismiss = { showNewMessageDialog = false },
            onStart = { address ->
                showNewMessageDialog = false
                onNewChat(address)
            },
        )
    }

    pendingDelete?.let { conversation ->
        ConfirmDialog(
            title = stringResource(R.string.conversations_delete_title),
            text =
                stringResource(
                    R.string.conversations_delete_text,
                    conversation.title.ifBlank { stringResource(R.string.conversation_unknown) },
                ),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                pendingDelete = null
                viewModel.deleteConversation(conversation.threadId)
            },
            onDismiss = { pendingDelete = null },
        )
    }

    pendingBlock?.let { conversation ->
        ConfirmDialog(
            title = stringResource(R.string.conversations_block_title),
            text =
                stringResource(
                    R.string.conversations_block_text,
                    conversation.title.ifBlank { stringResource(R.string.conversation_unknown) },
                ),
            confirmLabel = stringResource(R.string.conversations_block_confirm),
            onConfirm = {
                pendingBlock = null
                viewModel.blockConversation(conversation)
            },
            onDismiss = { pendingBlock = null },
        )
    }
}

@Composable
private fun ConversationsEventEffect(
    event: ConversationsEvent?,
    snackbarHostState: SnackbarHostState,
    onEventHandled: () -> Unit,
) {
    val context = LocalContext.current
    val deletedText = stringResource(R.string.conversations_deleted)
    val deleteFailedText = stringResource(R.string.conversations_delete_failed)
    val archivedText = stringResource(R.string.conversations_archived)
    val blockedText = stringResource(R.string.conversations_blocked)
    LaunchedEffect(event) {
        val message =
            when (event) {
                is ConversationsEvent.Deleted -> {
                    IncomingSmsNotifier.cancel(context, event.threadId)
                    deletedText
                }
                ConversationsEvent.DeleteFailed -> deleteFailedText
                ConversationsEvent.Archived -> archivedText
                ConversationsEvent.Blocked -> blockedText
                null -> null
            }
        if (message != null) {
            // Событие считаем обработанным до показа снекбара: если экран уйдёт из
            // композиции раньше, чем снекбар закроется, событие не всплывёт повторно.
            onEventHandled()
            snackbarHostState.showSnackbar(message)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversationsScaffold(
    uiState: ConversationsUiState,
    isDefaultSms: Boolean,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?) -> Unit,
    onNewMessageClick: () -> Unit,
    onSetDefault: () -> Unit,
    onDeleteRequest: (ConversationSummary) -> Unit,
    onArchiveRequest: (ConversationSummary) -> Unit,
    onBlockRequest: (ConversationSummary) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.conversations_title)) },
                actions = {
                    IconButton(
                        onClick = onOpenArchive,
                        modifier = Modifier.testTag("open_archive"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Archive,
                            contentDescription = stringResource(R.string.conversations_action_archive),
                        )
                    }
                    IconButton(
                        onClick = onOpenBlocked,
                        modifier = Modifier.testTag("open_blocked"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = stringResource(R.string.conversations_action_blocked),
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.conversations_action_settings),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewMessageClick,
                shape = PillShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_message_fab"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.new_message_title),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
        ) {
            SearchField(
                value = uiState.query,
                onValueChange = onQueryChange,
            )
            if (!isDefaultSms) {
                DefaultSmsBanner(
                    onSetDefault = onSetDefault,
                    modifier =
                        Modifier
                            .padding(horizontal = spacing.m)
                            .padding(top = spacing.m),
                )
            }
            Box(modifier = Modifier.fillMaxSize()) {
                when (val content = uiState.content) {
                    Loadable.Loading -> LoadingState()
                    is Loadable.Error ->
                        ErrorState(
                            icon = Icons.Filled.ErrorOutline,
                            title = stringResource(R.string.conversations_load_error),
                            retryLabel = stringResource(R.string.retry),
                            onRetry = onRetry,
                        )
                    Loadable.Empty ->
                        ConversationsEmptyState(query = "")
                    is Loadable.Content ->
                        if (content.data.active.isEmpty()) {
                            ConversationsEmptyState(query = uiState.query)
                        } else {
                            ConversationList(
                                conversations = content.data.active,
                                onOpenChat = { conversation ->
                                    onOpenChat(
                                        conversation.threadId,
                                        conversation.primary?.address.orEmpty(),
                                        conversation.title,
                                        conversation.primary?.contactId,
                                    )
                                },
                                onDeleteRequest = onDeleteRequest,
                                onToggleArchive = onArchiveRequest,
                                onBlockRequest = onBlockRequest,
                                bottomPadding = innerPadding.calculateBottomPadding() + spacing.fabClearance,
                            )
                        }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PermissionGate(
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.conversations_title)) })
        },
    ) { innerPadding ->
        EmptyState(
            icon = Icons.AutoMirrored.Filled.Chat,
            title = stringResource(R.string.permission_title),
            description = stringResource(R.string.permission_rationale),
            primaryLabel = stringResource(R.string.permission_allow),
            onPrimaryClick = onAllow,
            secondaryLabel = stringResource(R.string.permission_open_settings),
            onSecondaryClick = onOpenSettings,
            modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
        )
    }
}

@Composable
private fun ConversationsEmptyState(query: String) {
    if (query.isBlank()) {
        EmptyState(
            icon = Icons.AutoMirrored.Filled.Chat,
            title = stringResource(R.string.conversations_empty_title),
            description = stringResource(R.string.conversations_empty_subtitle),
        )
    } else {
        EmptyState(
            icon = Icons.Filled.SearchOff,
            title = stringResource(R.string.conversations_search_empty, query.trim()),
        )
    }
}
