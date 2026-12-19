package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ErrorOutline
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.presentation.chat.components.MessageBubble
import com.m4isper.messagesapp.presentation.chat.components.MessageComposer
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.format.formatChatDayHeader
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.incoming.VisibleChat
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.LoadingState
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import com.m4isper.messagesapp.ui.theme.PillShape
import dev.zacsweers.metrox.viewmodel.metroViewModel
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    threadId: Long?,
    address: String?,
    title: String,
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(threadId, address, title) {
        viewModel.open(threadId = threadId, address = address, title = title)
    }

    val messages = (uiState.content as? Loadable.Content)?.data
    LifecycleResumeEffect(uiState.threadId) {
        val threadId = uiState.threadId
        if (threadId != null) VisibleChat.enter(threadId)
        onPauseOrDispose { if (threadId != null) VisibleChat.leave(threadId) }
    }
    LaunchedEffect(uiState.threadId, messages?.size) {
        val threadId = uiState.threadId
        if (threadId != null && messages != null) {
            // Переписка на экране: уведомление по ней больше не нужно, а входящие прочитаны.
            IncomingSmsNotifier.cancel(context, threadId)
            viewModel.markRead()
        }
    }
    LaunchedEffect(uiState.threadId) {
        uiState.threadId?.let { IncomingSmsNotifier.cancel(context, it) }
    }
    SendFailureEffect(
        event = uiState.event,
        snackbarHostState = snackbarHostState,
        onHandled = viewModel::onEventHandled,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.title.ifBlank { stringResource(R.string.conversation_unknown) },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
            )
        },
        bottomBar = {
            MessageComposer(
                draft = uiState.draft,
                onDraftChange = viewModel::onDraftChange,
                onSend = viewModel::send,
                sending = uiState.isSending,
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
                        )
                }
            }
        }
    }
}

@Composable
private fun SendFailureEffect(
    event: ChatEvent?,
    snackbarHostState: SnackbarHostState,
    onHandled: () -> Unit,
) {
    val notDefaultText = stringResource(R.string.chat_send_failed_not_default)
    val permissionText = stringResource(R.string.chat_send_failed_permission)
    val genericFailureText = stringResource(R.string.chat_send_failed_generic)
    LaunchedEffect(event) {
        val failure = event as? ChatEvent.SendFailed ?: return@LaunchedEffect
        val text =
            when (failure.reason) {
                SendFailureReason.NOT_DEFAULT_SMS_APP -> notDefaultText
                SendFailureReason.PERMISSION_DENIED -> permissionText
                else -> genericFailureText
            }
        snackbarHostState.showSnackbar(text)
        onHandled()
    }
}

@Composable
private fun ChatTimelineList(
    messages: List<Message>,
    threadId: Long?,
    bottomPadding: androidx.compose.ui.unit.Dp,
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
