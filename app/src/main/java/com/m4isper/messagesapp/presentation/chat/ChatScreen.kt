package com.m4isper.messagesapp.presentation.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.presentation.chat.components.MessageBubble
import com.m4isper.messagesapp.presentation.chat.components.MessageComposer
import com.m4isper.messagesapp.presentation.chat.components.SimSelector
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.contacts.addContact
import com.m4isper.messagesapp.presentation.common.contacts.dialNumber
import com.m4isper.messagesapp.presentation.common.contacts.openContact
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatChatDayHeader
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.incoming.VisibleChat
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.adaptive.ReadingWidth
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.LoadingState
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import com.m4isper.messagesapp.ui.theme.PillShape
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    threadId: Long?,
    address: String?,
    title: String,
    contactId: Long?,
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<Message?>(null) }

    LaunchedEffect(threadId, address, title, contactId) {
        viewModel.open(threadId = threadId, address = address, title = title, contactId = contactId)
    }

    val messages = (uiState.content as? Loadable.Content)?.data
    LifecycleResumeEffect(uiState.threadId) {
        val visibleThreadId = uiState.threadId
        if (visibleThreadId != null) VisibleChat.enter(visibleThreadId)
        onPauseOrDispose { if (visibleThreadId != null) VisibleChat.leave(visibleThreadId) }
    }
    LaunchedEffect(uiState.threadId, messages?.size) {
        val visibleThreadId = uiState.threadId
        if (visibleThreadId != null && messages != null) {
            // Переписка на экране: уведомление по ней больше не нужно, а входящие прочитаны.
            IncomingSmsNotifier.cancel(context, visibleThreadId)
            viewModel.markRead()
        }
    }
    LaunchedEffect(uiState.threadId) {
        uiState.threadId?.let { IncomingSmsNotifier.cancel(context, it) }
    }
    ChatEventEffect(
        event = uiState.event,
        snackbarHostState = snackbarHostState,
        onHandled = viewModel::onEventHandled,
    )

    val copiedText = stringResource(R.string.chat_copied)
    val onCopy: (Message) -> Unit = { message ->
        context
            .getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText(null, message.body))
        // На Android 13+ система сама показывает подтверждение копирования.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            scope.launch { snackbarHostState.showSnackbar(copiedText) }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ChatTopBar(
                title = uiState.title,
                address = uiState.address,
                contactId = uiState.contactId,
                showBackButton = showBackButton,
                onBack = onBack,
            )
        },
        bottomBar = {
            ChatBottomBar(
                draft = uiState.draft,
                onDraftChange = viewModel::onDraftChange,
                onSend = viewModel::send,
                sending = uiState.isSending,
                sims = uiState.sims,
                chosenSimId = uiState.chosenSimId,
                defaultSimId = uiState.defaultSimId,
                onSelectSim = viewModel::chooseSim,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
        ) {
            ReadingColumn {
                when (val content = uiState.content) {
                    Loadable.Loading -> LoadingState()
                    is Loadable.Error ->
                        ErrorState(
                            icon = Icons.Filled.ErrorOutline,
                            title = stringResource(R.string.chat_load_error),
                            retryLabel = stringResource(R.string.retry),
                            onRetry = viewModel::refresh,
                        )
                    Loadable.Empty ->
                        EmptyState(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            title = stringResource(R.string.chat_empty),
                            description = stringResource(R.string.chat_new_hint),
                        )
                    is Loadable.Content ->
                        ChatTimelineList(
                            messages = content.data,
                            threadId = uiState.threadId,
                            bottomPadding = innerPadding.calculateBottomPadding() + spacing.s,
                            onRetry = viewModel::retry,
                            onCopy = onCopy,
                            onDelete = { pendingDelete = it },
                        )
                }
            }
        }
    }

    pendingDelete?.let { message ->
        ConfirmDialog(
            title = stringResource(R.string.chat_delete_message_title),
            text = stringResource(R.string.chat_delete_message_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                pendingDelete = null
                viewModel.deleteMessage(message)
            },
            onDismiss = { pendingDelete = null },
            danger = true,
        )
    }
}

@Composable
private fun ChatBottomBar(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    sending: Boolean,
    sims: List<SimInfo>,
    chosenSimId: Int?,
    defaultSimId: Int?,
    onSelectSim: (Int?) -> Unit,
) {
    ReadingWidth {
        Column {
            // Чип выбора SIM имеет смысл только при нескольких активных картах.
            if (sims.size > 1) {
                SimSelector(
                    sims = sims,
                    chosenSimId = chosenSimId,
                    defaultSimId = defaultSimId,
                    onSelect = onSelectSim,
                )
            }
            MessageComposer(
                draft = draft,
                onDraftChange = onDraftChange,
                onSend = onSend,
                sending = sending,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatTopBar(
    title: String,
    address: String,
    contactId: Long?,
    showBackButton: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    BoxWithConstraints {
        // На широком окне без стрелки заголовок и действия встают по границам
        // читаемой колонки — той же, что у сообщений и композера под панелью.
        val edgeInset =
            if (showBackButton) {
                0.dp
            } else {
                ((maxWidth - spacing.contentMaxWidth) / 2 - spacing.xs).coerceAtLeast(0.dp)
            }
        TopAppBar(
            title = {
                Text(
                    text = title.ifBlank { stringResource(R.string.conversation_unknown) }.displayLabel(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = edgeInset),
                )
            },
            navigationIcon = {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.chat_back),
                        )
                    }
                }
            },
            actions = {
                if (address.isNotBlank()) {
                    Row(modifier = Modifier.padding(end = edgeInset)) {
                        IconButton(
                            onClick = { dialNumber(context, address) },
                            modifier = Modifier.testTag("chat_call"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = stringResource(R.string.chat_action_call),
                            )
                        }
                        IconButton(
                            onClick = {
                                if (contactId != null) openContact(context, contactId) else addContact(context, address)
                            },
                            modifier = Modifier.testTag("chat_contact"),
                        ) {
                            Icon(
                                imageVector = if (contactId != null) Icons.Filled.Person else Icons.Filled.PersonAdd,
                                contentDescription =
                                    stringResource(
                                        if (contactId != null) {
                                            R.string.chat_action_contact
                                        } else {
                                            R.string.chat_action_add_contact
                                        },
                                    ),
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun ChatEventEffect(
    event: ChatEvent?,
    snackbarHostState: SnackbarHostState,
    onHandled: () -> Unit,
) {
    val notDefaultText = stringResource(R.string.chat_send_failed_not_default)
    val permissionText = stringResource(R.string.chat_send_failed_permission)
    val genericFailureText = stringResource(R.string.chat_send_failed_generic)
    val deleteFailedText = stringResource(R.string.chat_delete_failed)
    val currentEvent by rememberUpdatedState(event)
    val currentOnHandled by rememberUpdatedState(onHandled)
    // Эффект не перезапускается на сброс события в null: иначе показ снекбара
    // отменялся бы вместе с корутиной эффекта.
    LaunchedEffect(Unit) {
        snapshotFlow { currentEvent }
            .filterNotNull()
            .collect { pending ->
                val text =
                    when (pending) {
                        is ChatEvent.SendFailed ->
                            when (pending.reason) {
                                SendFailureReason.NOT_DEFAULT_SMS_APP -> notDefaultText
                                SendFailureReason.PERMISSION_DENIED -> permissionText
                                else -> genericFailureText
                            }
                        ChatEvent.MessageNotDeleted -> deleteFailedText
                    }
                // Событие считаем обработанным до показа снекбара: если экран уйдёт из
                // композиции раньше, чем снекбар закроется, событие не всплывёт повторно.
                currentOnHandled()
                snackbarHostState.showSnackbar(text)
            }
    }
}

@Composable
private fun ChatTimelineList(
    messages: List<Message>,
    threadId: Long?,
    bottomPadding: Dp,
    onRetry: (Message) -> Unit,
    onCopy: (Message) -> Unit,
    onDelete: (Message) -> Unit,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val today = LocalDate.now(zone)
    val todayLabel = stringResource(R.string.date_today)
    val yesterdayLabel = stringResource(R.string.date_yesterday)
    val timeline = remember(messages, zone) { buildChatTimeline(messages, zone) }
    val listState = rememberLazyListState()
    var initialScrollDone by remember(threadId) { mutableStateOf(false) }

    LaunchedEffect(timeline.size, threadId) {
        if (timeline.isEmpty()) return@LaunchedEffect
        val lastIndex = timeline.lastIndex
        if (initialScrollDone) {
            listState.animateScrollToItem(lastIndex)
        } else {
            listState.scrollToItem(lastIndex)
            initialScrollDone = true
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("chat_list"),
        contentPadding = PaddingValues(start = spacing.m, end = spacing.m, top = spacing.s, bottom = bottomPadding),
    ) {
        items(
            items = timeline,
            key = { item -> item.key },
        ) { item ->
            when (item) {
                is ChatTimelineItem.DayHeader ->
                    DayHeader(
                        text = formatChatDayHeader(item.date, today, locale, todayLabel, yesterdayLabel),
                    )
                is ChatTimelineItem.Bubble ->
                    MessageBubble(
                        message = item.message,
                        onRetry = { onRetry(item.message) },
                        onCopy = { onCopy(item.message) },
                        onDelete = { onDelete(item.message) },
                        modifier = Modifier.padding(vertical = spacing.xs),
                    )
            }
        }
    }
}

@Composable
private fun DayHeader(text: String) {
    val spacing = LocalSpacing.current
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = PillShape,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.xs),
            )
        }
    }
}
