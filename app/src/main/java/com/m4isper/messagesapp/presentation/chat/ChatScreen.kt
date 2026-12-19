package com.m4isper.messagesapp.presentation.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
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
import com.m4isper.messagesapp.ui.components.AppMenu
import com.m4isper.messagesapp.ui.components.AppMenuItem
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.HapticImpact
import com.m4isper.messagesapp.ui.components.performHapticFeedback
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
    isGroup: Boolean,
    prefill: String? = null,
    onForward: (ConversationSummary, String) -> Unit = { _, _ -> },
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
    var detailMessage by remember { mutableStateOf<Message?>(null) }
    var forwardMessage by remember { mutableStateOf<Message?>(null) }
    val inputFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var autoFocusRequested by remember { mutableStateOf(false) }

    LaunchedEffect(threadId, address, title, contactId, prefill) {
        viewModel.open(threadId = threadId, address = address, title = title, contactId = contactId, prefill = prefill)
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
        onRetry = viewModel::retry,
    )
    // Новый пустой чат (SENDTO/«Новое сообщение») сразу открывает клавиатуру:
    // для существующих переписок поле ввода не фокусируем, чтобы не мешать чтению.
    LaunchedEffect(uiState.threadId, uiState.address, uiState.content) {
        if (shouldAutoFocusNewChat(uiState.threadId, uiState.address, uiState.content, autoFocusRequested)) {
            autoFocusRequested = true
            runCatching { inputFocusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    val copiedText = stringResource(R.string.chat_copied)
    val onCopyOtp: (String) -> Unit = { code -> copyToClipboard(context, code, copiedText) }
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
                threadId = uiState.threadId,
                showBackButton = showBackButton,
                onBack = onBack,
                onCopyNumber = { copyToClipboard(context, uiState.address, copiedText) },
                onMarkUnread =
                    if (uiState.threadId != null) {
                        { viewModel.markUnreadAndClose(onBack) }
                    } else {
                        null
                    },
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
                focusRequester = inputFocusRequester,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            ReadingColumn {
                ChatContent(
                    content = uiState.content,
                    threadId = uiState.threadId,
                    showGroupSenders = isGroup,
                    bottomPadding = spacing.s,
                    onRefresh = viewModel::refresh,
                    onRetry = viewModel::retry,
                    onCopy = onCopy,
                    onCopyOtp = onCopyOtp,
                    onShare = { message -> shareMessage(context, message.body) },
                    onForward = { message -> forwardMessage = message },
                    onDelete = { pendingDelete = it },
                    onDetails = { detailMessage = it },
                )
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

    detailMessage?.let { message ->
        MessageDetailsDialog(
            message = message,
            sims = uiState.sims,
            onDismiss = { detailMessage = null },
        )
    }

    forwardMessage?.let { message ->
        ForwardSheet(
            targets = uiState.forwardTargets,
            onPick = { target ->
                forwardMessage = null
                onForward(target, message.body)
            },
            onDismiss = { forwardMessage = null },
        )
    }
}

/** Копирует текст в буфер; на Android 13+ системное подтверждение уже показывает сама система. */
private fun copyToClipboard(
    context: Context,
    text: String,
    copiedLabel: String,
) {
    if (text.isBlank()) return
    context
        .getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText(null, text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, copiedLabel, Toast.LENGTH_SHORT).show()
    }
}

/** Автофокус нужен только новому пустому чату (SENDTO/«Новое сообщение»), и один раз. */
internal fun shouldAutoFocusNewChat(
    threadId: Long?,
    address: String,
    content: Loadable<List<Message>>,
    alreadyRequested: Boolean,
): Boolean {
    if (alreadyRequested || threadId != null || address.isBlank()) return false
    return content == Loadable.Empty
}

@Composable
private fun ChatContent(
    content: Loadable<List<Message>>,
    threadId: Long?,
    showGroupSenders: Boolean,
    bottomPadding: Dp,
    onRefresh: () -> Unit,
    onRetry: (Message) -> Unit,
    onCopy: (Message) -> Unit,
    onCopyOtp: (String) -> Unit,
    onShare: (Message) -> Unit,
    onForward: (Message) -> Unit,
    onDelete: (Message) -> Unit,
    onDetails: (Message) -> Unit,
) {
    when (content) {
        Loadable.Loading -> ChatBubblesSkeleton()
        is Loadable.Error ->
            ErrorState(
                icon = Icons.Filled.ErrorOutline,
                title = stringResource(R.string.chat_load_error),
                retryLabel = stringResource(R.string.retry),
                onRetry = onRefresh,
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
                threadId = threadId,
                showGroupSenders = showGroupSenders,
                bottomPadding = bottomPadding,
                onRetry = onRetry,
                onCopy = onCopy,
                onCopyOtp = onCopyOtp,
                onShare = onShare,
                onForward = onForward,
                onDelete = onDelete,
                onDetails = onDetails,
            )
    }
}

private fun shareMessage(
    context: Context,
    body: String,
) {
    if (body.isBlank()) return
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, body)
    runCatching { context.startActivity(Intent.createChooser(send, context.getString(R.string.action_share))) }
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
    focusRequester: FocusRequester?,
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
                focusRequester = focusRequester,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatTopBar(
    title: String,
    address: String?,
    contactId: Long?,
    threadId: Long?,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onCopyNumber: () -> Unit,
    onMarkUnread: (() -> Unit)?,
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    var menuOpen by remember { mutableStateOf(false) }
    val mainTitle = title.ifBlank { stringResource(R.string.conversation_unknown) }.displayLabel()
    val number = address.orEmpty().displayLabel()
    // Для сохранённого контакта шапка показывает и номер: по нему видно, на какой
    // из нескольких телефонов уйдёт сообщение и куда звонить.
    val showNumber = number.isNotBlank() && number != mainTitle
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
                Column(modifier = Modifier.padding(start = edgeInset)) {
                    Text(
                        text = mainTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showNumber) {
                        Text(
                            text = number,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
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
                if (!address.isNullOrBlank()) {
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
                        Box {
                            IconButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.testTag("chat_more"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.action_more),
                                )
                            }
                            AppMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                AppMenuItem(
                                    text = stringResource(R.string.chat_copy_number),
                                    onClick = {
                                        menuOpen = false
                                        onCopyNumber()
                                    },
                                    icon = Icons.Filled.ContentCopy,
                                )
                                if (onMarkUnread != null) {
                                    AppMenuItem(
                                        text = stringResource(R.string.conversations_menu_mark_unread),
                                        onClick = {
                                            menuOpen = false
                                            onMarkUnread()
                                        },
                                        icon = Icons.Filled.MarkChatUnread,
                                    )
                                }
                            }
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
    onRetry: (Message) -> Unit,
) {
    val context = LocalContext.current
    val notDefaultText = stringResource(R.string.chat_send_failed_not_default)
    val permissionText = stringResource(R.string.chat_send_failed_permission)
    val genericFailureText = stringResource(R.string.chat_send_failed_generic)
    val deleteFailedText = stringResource(R.string.chat_delete_failed)
    val failedText = stringResource(R.string.chat_status_failed)
    val retryText = stringResource(R.string.retry)
    val currentEvent by rememberUpdatedState(event)
    val currentOnHandled by rememberUpdatedState(onHandled)
    val currentOnRetry by rememberUpdatedState(onRetry)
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
                        is ChatEvent.Failed -> failedText
                        ChatEvent.MessageNotDeleted -> deleteFailedText
                    }
                // Событие считаем обработанным до показа снекбара: если экран уйдёт из
                // композиции раньше, чем снекбар закроется, событие не всплывёт повторно.
                currentOnHandled()
                if (pending is ChatEvent.Failed) {
                    // Асинхронный провал отправки: сообщение уже failed-пузырём,
                    // снекбар предлагает повторить, не заставляя икать пузырь.
                    val result =
                        snackbarHostState.showSnackbar(
                            message = text,
                            actionLabel = retryText,
                            withDismissAction = true,
                            duration = SnackbarDuration.Long,
                        )
                    if (result == SnackbarResult.ActionPerformed) {
                        currentOnRetry(pending.message)
                        performHapticFeedback(context, HapticImpact.Light)
                    }
                } else {
                    snackbarHostState.showSnackbar(text)
                }
            }
    }
}

@Composable
private fun ChatBubblesSkeleton(modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current
    val transition = rememberInfiniteTransition(label = "chat_skeleton")
    val alpha by transition.animateFloat(
        initialValue = SKELETON_MIN_ALPHA,
        targetValue = SKELETON_MAX_ALPHA,
        animationSpec = infiniteRepeatable(tween(SKELETON_PULSE_MS), RepeatMode.Reverse),
        label = "chat_skeleton_alpha",
    )
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = spacing.m, vertical = spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        repeat(SKELETON_ROWS) { index ->
            val outgoing = index % 2 == 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
            ) {
                Box(
                    modifier =
                        Modifier
                            .widthIn(max = SKELETON_MAX_WIDTH)
                            .fillMaxWidth(if (outgoing) SKELETON_WIDE_FRACTION else SKELETON_NARROW_FRACTION)
                            .height(SKELETON_HEIGHT)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)),
                )
            }
        }
    }
}

@Composable
private fun ChatTimelineList(
    messages: List<Message>,
    threadId: Long?,
    showGroupSenders: Boolean,
    bottomPadding: Dp,
    onRetry: (Message) -> Unit,
    onCopy: (Message) -> Unit,
    onCopyOtp: (String) -> Unit,
    onShare: (Message) -> Unit,
    onForward: (Message) -> Unit,
    onDelete: (Message) -> Unit,
    onDetails: (Message) -> Unit,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val today = LocalDate.now(zone)
    val todayLabel = stringResource(R.string.date_today)
    val yesterdayLabel = stringResource(R.string.date_yesterday)
    val scrollToLatestLabel = stringResource(R.string.chat_scroll_to_latest)
    val timeline = remember(messages, zone) { buildChatTimeline(messages, zone) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var initialScrollDone by remember(threadId) { mutableStateOf(false) }
    var previousCount by remember(threadId) { mutableStateOf(0) }
    var unseenNew by remember(threadId) { mutableStateOf(false) }
    var selectingKey by remember(threadId) { mutableStateOf<String?>(null) }

    LaunchedEffect(timeline.size, threadId) {
        if (timeline.isEmpty()) {
            previousCount = 0
            return@LaunchedEffect
        }
        val lastIndex = timeline.lastIndex
        if (!initialScrollDone || previousCount == 0) {
            listState.scrollToItem(lastIndex)
            initialScrollDone = true
            previousCount = timeline.size
            unseenNew = false
            return@LaunchedEffect
        }
        val previous = previousCount
        val visibleLast =
            listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: -1
        val appended = timeline.size > previous
        val ownLast =
            appended && (timeline.lastOrNull() as? ChatTimelineItem.Bubble)?.message?.isOutgoing == true
        previousCount = timeline.size
        if (!appended) return@LaunchedEffect
        if (shouldAutoScrollToLatest(previous, visibleLast, ownLast)) {
            unseenNew = false
            listState.animateScrollToItem(lastIndex)
        } else {
            // Пользователь читает историю: не дёргаем ленту, а показываем кнопку «к последним».
            unseenNew = true
        }
    }
    // Пользователь сам докрутил до низа — кнопка «к последним» больше не нужна.
    LaunchedEffect(listState) {
        snapshotFlow { !listState.canScrollForward }.collect { atEnd ->
            if (atEnd) unseenNew = false
        }
    }
    BackHandler(enabled = selectingKey != null) { selectingKey = null }

    Box(modifier = Modifier.fillMaxSize()) {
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
                    is ChatTimelineItem.Bubble -> {
                        val message = item.message
                        val key = message.stableKey
                        MessageBubble(
                            message = message,
                            showSender = showGroupSenders,
                            selecting = selectingKey == key,
                            hasSelection = selectingKey != null,
                            onSelect = { selectingKey = key },
                            onExitSelection = { selectingKey = null },
                            onRetry = { onRetry(message) },
                            onCopy = { onCopy(message) },
                            onShare = { onShare(message) },
                            onForward = { onForward(message) },
                            onDetails = { onDetails(message) },
                            onCopyOtp = onCopyOtp,
                            onDelete = { onDelete(message) },
                            modifier = Modifier.padding(vertical = spacing.xs),
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = unseenNew,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = spacing.m, bottom = spacing.s),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            SmallFloatingActionButton(
                onClick = {
                    unseenNew = false
                    scope.launch { listState.animateScrollToItem(timeline.lastIndex) }
                },
                modifier = Modifier.testTag("chat_scroll_to_latest"),
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = scrollToLatestLabel,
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

private const val SKELETON_ROWS = 4
private const val SKELETON_MIN_ALPHA = 0.35f
private const val SKELETON_MAX_ALPHA = 0.75f
private const val SKELETON_PULSE_MS = 800
private const val SKELETON_WIDE_FRACTION = 0.72f
private const val SKELETON_NARROW_FRACTION = 0.55f
private val SKELETON_HEIGHT = 56.dp
private val SKELETON_MAX_WIDTH = 420.dp
