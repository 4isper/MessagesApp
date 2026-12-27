package com.m4isper.messagesapp.presentation.chat

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Snooze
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.mms.MmsLimits
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.chat.components.ChatComposerTray
import com.m4isper.messagesapp.presentation.chat.components.MessageBubble
import com.m4isper.messagesapp.presentation.chat.components.MessageComposer
import com.m4isper.messagesapp.presentation.chat.components.ReplyPreview
import com.m4isper.messagesapp.presentation.chat.components.SimPickerSheet
import com.m4isper.messagesapp.presentation.chat.components.VoiceRecordingBar
import com.m4isper.messagesapp.presentation.chat.components.simBadgeLabel
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.contacts.addContact
import com.m4isper.messagesapp.presentation.common.contacts.dialNumber
import com.m4isper.messagesapp.presentation.common.contacts.openContact
import com.m4isper.messagesapp.presentation.common.contacts.pickContactIntent
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatChatDayHeader
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.presentation.common.permissions.hasPermission
import com.m4isper.messagesapp.presentation.security.AppLockScreen
import com.m4isper.messagesapp.presentation.security.PinSetupSheet
import com.m4isper.messagesapp.presentation.snooze.ConversationSnoozeSheet
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.adaptive.ReadingWidth
import com.m4isper.messagesapp.ui.components.AppMenu
import com.m4isper.messagesapp.ui.components.AppMenuItem
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.HapticImpact
import com.m4isper.messagesapp.ui.components.ScreenKeyShortcuts
import com.m4isper.messagesapp.ui.components.performHapticFeedback
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import com.m4isper.messagesapp.ui.theme.PillShape
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("CyclomaticComplexMethod") // Осознанно: экран собирает чат, поиск, листы и диалоги в одном месте.
@Composable
fun ChatScreen(
    threadId: Long?,
    address: String?,
    title: String,
    contactId: Long?,
    isGroup: Boolean,
    prefill: String? = null,
    focusMessageKey: String? = null,
    extraAddresses: List<String> = emptyList(),
    onForward: (ConversationSummary, String) -> Unit = { _, _ -> },
    onSpamRules: () -> Unit = {},
    onExportChat: (Long) -> Unit = {},
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Открытие чата закрывает напоминание ответить: пользователь уже в переписке.
    LaunchedEffect(uiState.threadId) {
        uiState.threadId?.let { threadId -> ReplyReminderScheduler.cancel(context, threadId) }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<Message?>(null) }
    var detailMessage by remember { mutableStateOf<Message?>(null) }
    var forwardText by remember { mutableStateOf<String?>(null) }
    var forwardFromBatch by remember { mutableStateOf(false) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var dateJumpMillis by remember { mutableStateOf<Long?>(null) }
    var confirmSpam by remember { mutableStateOf(false) }
    var templatesOpen by remember { mutableStateOf(false) }
    var scheduleOpen by remember { mutableStateOf(false) }
    var attachmentSheetOpen by remember { mutableStateOf(false) }
    var soundSheetOpen by remember { mutableStateOf(false) }
    var autoReplyTextDialogOpen by remember { mutableStateOf(false) }
    var snoozeSheetOpen by remember { mutableStateOf(false) }
    var reminderSheetOpen by remember { mutableStateOf(false) }
    var appLockSetupOpen by remember { mutableStateOf(false) }
    // Перетаскивание файлов из других приложений в область чата добавляет их в черновик MMS.
    val dropTarget =
        remember(viewModel) {
            AttachmentDropTargetState { uris -> viewModel.addAttachments(uris) }
        }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingBatchDelete by remember { mutableStateOf<List<Message>?>(null) }
    // Текстовое выделение в пузыре поднято из ленты: Esc снимает его раньше выхода из чата.
    var selectingKey by remember(threadId) { mutableStateOf<String?>(null) }
    // Фокус с клавиатуры внутри чата: на широком экране он решает, кому адресованы горячие клавиши.
    var chatHasFocus by remember { mutableStateOf(false) }
    val inputFocusRequester = remember { FocusRequester() }
    val subjectFocusRequester = remember { FocusRequester() }
    var focusSubjectRequested by remember { mutableStateOf(false) }
    var subjectEditing by remember { mutableStateOf(false) }
    val chatRootFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var matchIndex by remember { mutableStateOf(0) }
    val photoPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickMultipleVisualMedia(MmsLimits.MAX_ATTACHMENTS),
        ) { uris ->
            viewModel.addAttachments(uris.map { uri -> uri.toString() })
        }
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            viewModel.addAttachments(uris.map { uri -> uri.toString() })
        }
    // Выбор телефона контакта: «Контакты» (или системный выбор) отдают строку Data
    // либо lookup-URI, который превращается во вложение vCard.
    val contactPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val picked = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && picked != null) {
                viewModel.addContactVCard(picked.toString())
            }
        }
    val contactsPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                ignoreFailure {
                    contactPicker.launch(pickContactIntent(context))
                }
            } else {
                Toast.makeText(context, R.string.chat_attach_contact_denied, Toast.LENGTH_SHORT).show()
            }
        }
    val soundPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val picked =
                    result.data?.let { data ->
                        IntentCompat.getParcelableExtra(
                            data,
                            RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                            Uri::class.java,
                        )
                    }
                val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                viewModel.setChatSound(picked?.takeIf { uri -> uri != defaultUri }?.toString())
            }
        }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePicture =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
            val uri = pendingCameraUri
            pendingCameraUri = null
            if (captured && uri != null) viewModel.addAttachments(listOf(uri.toString()))
        }
    var recordingStartedAt by remember { mutableStateOf<Long?>(null) }
    var recordingSeconds by remember { mutableStateOf(0) }
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val startRecording: () -> Unit = {
        if (voiceRecorder.start()) {
            recordingSeconds = 0
            recordingStartedAt = SystemClock.elapsedRealtime()
            focusManager.clearFocus()
            keyboard?.hide()
        } else {
            Toast.makeText(context, R.string.chat_recording_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val recordPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startRecording()
            } else {
                Toast.makeText(context, R.string.chat_recording_denied, Toast.LENGTH_SHORT).show()
            }
        }
    val startVoiceRecording: () -> Unit = {
        if (hasPermission(context, Manifest.permission.RECORD_AUDIO)) {
            startRecording()
        } else {
            recordPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    LaunchedEffect(recordingStartedAt) {
        val started = recordingStartedAt ?: return@LaunchedEffect
        while (true) {
            recordingSeconds = ((SystemClock.elapsedRealtime() - started) / MILLIS_PER_SECOND).toInt()
            delay(RECORDING_TICK_MS)
        }
    }
    DisposableEffect(Unit) {
        onDispose { voiceRecorder.cancel() }
    }

    LaunchedEffect(threadId, address, title, contactId, prefill, extraAddresses) {
        viewModel.open(
            threadId = threadId,
            address = address,
            title = title,
            contactId = contactId,
            prefill = prefill,
            extraAddresses = extraAddresses,
        )
    }

    // Пока не прочитаны флаги и защита, не показываем переписку: закрытый чат
    // не должен мигнуть содержимым до экрана ввода PIN.
    if (!uiState.lock.ready) {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {}
        return
    }
    if (uiState.lock.gateVisible) {
        AppLockScreen(
            pinHash = uiState.lock.pinHash,
            onUnlocked = viewModel::unlockChat,
            biometricsEnabled = uiState.lock.biometricsEnabled,
            modifier = modifier,
        )
        return
    }

    // Открытый чат забирает клавиатурный фокус себе: на широком экране горячие
    // клавиши адресуются открытой переписке, а не списку слева. Новый пустой чат
    // позже перехватывает фокус в композер через ChatPresenceEffects, а пока открыт
    // поиск, фокус держит его поле ввода.
    LaunchedEffect(threadId, address, searchOpen) {
        if (!searchOpen) ignoreFailure { chatRootFocusRequester.requestFocus() }
    }

    val messages = (uiState.content as? Loadable.Content)?.data
    val matchKeys = remember(messages, searchQuery) { matchMessageKeys(messages, searchQuery) }
    LaunchedEffect(searchQuery) { matchIndex = 0 }
    val safeMatch = safeMatchIndex(matchIndex, matchKeys.size)
    val activeMatchKey = matchKeys.getOrNull(safeMatch)
    val chatScheduled =
        remember(uiState.scheduled, uiState.address, uiState.threadId) {
            val address = uiState.address
            val threadId = uiState.threadId
            uiState.scheduled.filter { item ->
                (threadId != null && item.threadId == threadId) ||
                    (address.isNotBlank() && sameAddress(item.address, address))
            }
        }
    val messageList = messages.orEmpty()
    val pinnedMessage =
        remember(messageList, uiState.pinnedKeys) {
            uiState.pinnedKeys.firstNotNullOfOrNull { key ->
                messageList.firstOrNull { message -> message.stableKey == key }
            }
        }
    val lastIncomingBody =
        remember(messageList) { messageList.lastOrNull { message -> !message.isOutgoing }?.body }
    val templateSuggestions =
        remember(uiState.templates, lastIncomingBody) { suggestTemplates(uiState.templates, lastIncomingBody) }
    val printZone = remember { ZoneId.systemDefault() }
    val printTimePattern = rememberTimePattern()
    val printLocale = LocalConfiguration.current.locales[0]
    val printAttachmentPrefix = stringResource(R.string.chat_print_attachment_prefix)
    val printPrintedLabel = stringResource(R.string.chat_print_printed)
    val printJobLabel = stringResource(R.string.chat_print_job)
    val printUnknownTitle = stringResource(R.string.conversation_unknown)
    val printOutgoingLabel = stringResource(R.string.chat_reply_self)
    val transcriptFor: (String) -> List<TranscriptEntry> = { transcriptTitle ->
        val transcriptAt =
            formatMessageDateTime(System.currentTimeMillis(), printZone, printLocale, printTimePattern)
        buildChatTranscript(
            messages = messageList,
            title = transcriptTitle,
            printedAtLabel = "$printPrintedLabel: $transcriptAt",
            zone = printZone,
            locale = printLocale,
            timePattern = printTimePattern,
            outgoingLabel = printOutgoingLabel,
            attachmentLabel = { attachment ->
                "$printAttachmentPrefix ${attachment.fileName.ifBlank { attachment.contentType }}"
            },
        )
    }
    val hasFailedMessages =
        messageList.any { message ->
            message.isOutgoing && message.status == MessageStatus.FAILED
        }
    val selectedMessages = messageList.filter { message -> message.stableKey in selectedKeys }
    val selectedText = selectedMessages.joinToString(separator = "\n\n") { message -> message.body }
    val replyPreview =
        uiState.replyTo?.let { target ->
            ReplyPreview(
                sender =
                    if (target.isOutgoing) {
                        stringResource(R.string.chat_reply_self)
                    } else {
                        target.senderLabel.ifBlank { target.address }.displayLabel()
                    },
                text = target.body.ifBlank { stringResource(R.string.chat_mms_placeholder) },
            )
        }
    val clearBatchSelection = {
        selectionMode = false
        selectedKeys = emptySet()
    }
    BackHandler(enabled = selectionMode) { clearBatchSelection() }
    BackHandler(enabled = searchOpen) {
        searchOpen = false
        searchQuery = ""
    }
    ChatPresenceEffects(
        threadId = uiState.threadId,
        address = uiState.address,
        content = uiState.content,
        hasMessages = messages != null,
        onMarkRead = viewModel::markRead,
        onAutoFocus = {
            ignoreFailure { inputFocusRequester.requestFocus() }
            keyboard?.show()
        },
    )
    ChatEventEffect(
        event = uiState.event,
        snackbarHostState = snackbarHostState,
        onHandled = viewModel::onEventHandled,
        onRetry = viewModel::retry,
    )
    // Тема MMS выбрана в листе «+»: переводим фокус в появившееся поле темы,
    // иначе набранный текст продолжает уходить в тело сообщения.
    LaunchedEffect(focusSubjectRequested, uiState.subjectVisible) {
        if (focusSubjectRequested && uiState.subjectVisible) {
            withFrameNanos { }
            ignoreFailure { subjectFocusRequester.requestFocus() }
            keyboard?.show()
            focusSubjectRequested = false
        }
    }
    // Тема скрыта (отправка, очистка, смена диалога) — поле правки больше не нужно.
    LaunchedEffect(uiState.subjectVisible) {
        if (!uiState.subjectVisible) subjectEditing = false
    }
    val copiedText = stringResource(R.string.chat_copied)
    val scheduledCanceledText = stringResource(R.string.scheduled_canceled)
    val undoText = stringResource(R.string.action_undo)
    val spamMovedText = stringResource(R.string.chat_spam_moved)
    val spamRulesAction = stringResource(R.string.spam_rules_title)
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

    val chatSoundLabel =
        uiState.chatSoundUri?.let { uri ->
            runCatching { RingtoneManager.getRingtone(context, uri.toUri())?.getTitle(context) }
                .getOrNull()
                ?: stringResource(R.string.chat_sound_custom)
        } ?: stringResource(R.string.chat_sound_default)
    val soundPickerTitle = stringResource(R.string.chat_sound_pick)
    val canSendByShortcut =
        !uiState.isSending &&
            !uiState.isAttaching &&
            (uiState.draft.isNotBlank() || uiState.attachments.isNotEmpty() || uiState.subject.isNotBlank())

    ScreenKeyShortcuts(
        priority = CHAT_SHORTCUT_PRIORITY,
        isFocused = { chatHasFocus },
    ) { event ->
        val action =
            chatShortcutAction(
                event = event,
                searchOpen = searchOpen,
                selectionMode = selectionMode,
                textSelectionActive = selectingKey != null,
            ) ?: return@ScreenKeyShortcuts false
        when (action) {
            ChatShortcutAction.SEND -> if (canSendByShortcut) viewModel.send()
            ChatShortcutAction.OPEN_SEARCH -> searchOpen = true
            ChatShortcutAction.CLOSE_SEARCH -> {
                searchOpen = false
                searchQuery = ""
            }
            ChatShortcutAction.CLEAR_SELECTION -> {
                clearBatchSelection()
                ignoreFailure { chatRootFocusRequester.requestFocus() }
            }
            ChatShortcutAction.EXIT_TEXT_SELECTION -> {
                selectingKey = null
                ignoreFailure { chatRootFocusRequester.requestFocus() }
            }
            ChatShortcutAction.BACK -> onBack()
        }
        true
    }

    Scaffold(
        modifier =
            modifier
                .fillMaxSize()
                .onFocusChanged { chatHasFocus = it.hasFocus }
                .focusRequester(chatRootFocusRequester)
                .focusable()
                .chatDropTarget(dropTarget),
        topBar = {
            if (selectionMode) {
                ChatSelectionTopBar(
                    selectedCount = selectedMessages.size,
                    onClose = clearBatchSelection,
                    onCopy = {
                        copyToClipboard(context, selectedText, copiedText)
                        clearBatchSelection()
                    },
                    onShare = {
                        shareMessage(context, selectedText)
                        clearBatchSelection()
                    },
                    onForward = {
                        if (selectedMessages.isNotEmpty()) {
                            forwardText = selectedText
                            forwardFromBatch = true
                        }
                    },
                    onDelete = { if (selectedMessages.isNotEmpty()) pendingBatchDelete = selectedMessages },
                )
            } else {
                ChatTopBarHost(
                    searchOpen = searchOpen,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    matchesCount = matchKeys.size,
                    currentIndex = if (matchKeys.isEmpty()) 0 else safeMatch + 1,
                    onPrevMatch = {
                        if (matchKeys.isNotEmpty()) {
                            matchIndex =
                                (safeMatch - 1 + matchKeys.size) % matchKeys.size
                        }
                    },
                    onNextMatch = { if (matchKeys.isNotEmpty()) matchIndex = (safeMatch + 1) % matchKeys.size },
                    onCloseSearch = {
                        searchOpen = false
                        searchQuery = ""
                    },
                    title = uiState.title,
                    address = uiState.address,
                    contactId = uiState.contactId,
                    threadId = uiState.threadId,
                    showBackButton = showBackButton,
                    onBack = onBack,
                    onSearchOpen = { searchOpen = true },
                    onCopyNumber = { copyToClipboard(context, uiState.address, copiedText) },
                    onMarkUnread =
                        if (uiState.threadId != null) {
                            { viewModel.markUnreadAndClose(onBack) }
                        } else {
                            null
                        },
                    canSelectMessages = messageList.isNotEmpty(),
                    onSelectMessages = {
                        selectionMode = true
                        selectedKeys = emptySet()
                    },
                    canRetryAllFailed = hasFailedMessages,
                    onRetryAllFailed = viewModel::retryAllFailed,
                    onPrintClick =
                        if (messageList.isNotEmpty()) {
                            {
                                val printTitle = uiState.title.ifBlank { printUnknownTitle }
                                printChat(
                                    context = context,
                                    title = "$printJobLabel: $printTitle",
                                    entries = transcriptFor(printTitle),
                                )
                            }
                        } else {
                            null
                        },
                    onShareTranscriptClick =
                        if (messageList.isNotEmpty()) {
                            {
                                val shareTitle = uiState.title.ifBlank { printUnknownTitle }
                                shareMessage(context, transcriptToText(transcriptFor(shareTitle)))
                            }
                        } else {
                            null
                        },
                    onExportChatClick =
                        uiState.threadId?.takeIf { messageList.isNotEmpty() }?.let { exportThreadId ->
                            { onExportChat(exportThreadId) }
                        },
                    onGoToDate =
                        if (messageList.isNotEmpty()) {
                            { datePickerOpen = true }
                        } else {
                            null
                        },
                    onSpamClick =
                        if (uiState.address.isNotBlank()) {
                            { confirmSpam = true }
                        } else {
                            null
                        },
                    onSoundClick =
                        if (uiState.threadId != null) {
                            { soundSheetOpen = true }
                        } else {
                            null
                        },
                    onReminderClick =
                        if (uiState.threadId != null) {
                            { reminderSheetOpen = true }
                        } else {
                            null
                        },
                    chatSnoozed = uiState.chatSnoozedUntilMillis > System.currentTimeMillis(),
                    onSnoozeClick =
                        if (uiState.threadId != null) {
                            if (uiState.chatSnoozedUntilMillis > System.currentTimeMillis()) {
                                { viewModel.wakeChat() }
                            } else {
                                { snoozeSheetOpen = true }
                            }
                        } else {
                            null
                        },
                    chatLocked = uiState.lock.locked,
                    onLockClick =
                        if (uiState.threadId != null) {
                            {
                                when {
                                    uiState.lock.locked -> viewModel.setChatLocked(locked = false)
                                    uiState.lock.appLockEnabled && uiState.lock.pinHash.isNotEmpty() -> {
                                        viewModel.setChatLocked(locked = true)
                                    }
                                    else -> appLockSetupOpen = true
                                }
                            }
                        } else {
                            null
                        },
                )
            }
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
                scheduled = chatScheduled,
                onCancelScheduled = { id ->
                    val item = chatScheduled.firstOrNull { it.id == id }
                    viewModel.cancelScheduled(id)
                    if (item != null) {
                        scope.launch {
                            val result =
                                snackbarHostState.showSnackbar(
                                    message = scheduledCanceledText,
                                    actionLabel = undoText,
                                    duration = SnackbarDuration.Long,
                                )
                            if (result == SnackbarResult.ActionPerformed) viewModel.restoreScheduled(item)
                        }
                    }
                },
                templateSuggestions =
                    if (uiState.draft.isBlank() &&
                        !selectionMode
                    ) {
                        templateSuggestions
                    } else {
                        emptyList()
                    },
                onTemplateSuggestion = { template ->
                    viewModel.onDraftChange(
                        applyReplyTemplate(uiState.draft, applyTemplateVariables(template.text, uiState.title)),
                    )
                },
                attachments = uiState.attachments,
                isAttaching = uiState.isAttaching,
                onAddClick = { attachmentSheetOpen = true },
                onMicClick = startVoiceRecording,
                onRemoveAttachment = viewModel::removeAttachment,
                subject = uiState.subject,
                subjectVisible = uiState.subjectVisible,
                subjectEditing = subjectEditing,
                onSubjectChange = viewModel::onSubjectChange,
                onHideSubject = {
                    subjectEditing = false
                    viewModel.hideSubjectField()
                },
                onSubjectEditingDone = {
                    subjectEditing = false
                    if (uiState.subject.isBlank()) viewModel.hideSubjectField()
                },
                onSubjectChipClick = {
                    subjectEditing = true
                    focusSubjectRequested = true
                },
                subjectFocusRequester = subjectFocusRequester,
                replyTo = replyPreview,
                onCancelReply = viewModel::cancelReply,
                recordingSeconds = recordingStartedAt?.let { recordingSeconds },
                onStopRecording = {
                    val seconds = recordingSeconds
                    recordingStartedAt = null
                    recordingSeconds = 0
                    val uri = voiceRecorder.stop()
                    if (uri != null) {
                        viewModel.addVoiceAttachment(uri, seconds)
                    } else {
                        Toast.makeText(context, R.string.chat_recording_failed, Toast.LENGTH_SHORT).show()
                    }
                },
                onCancelRecording = {
                    recordingStartedAt = null
                    recordingSeconds = 0
                    voiceRecorder.cancel()
                },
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
                Column(modifier = Modifier.fillMaxSize()) {
                    pinnedMessage?.let { pinned ->
                        PinnedBanner(
                            text = pinned.body.ifBlank { stringResource(R.string.chat_mms_placeholder) },
                            onUnpin = { viewModel.togglePinned(pinned) },
                        )
                    }
                    val baseDensity = LocalDensity.current
                    val scaledDensity =
                        remember(baseDensity, uiState.chatTextSize) {
                            Density(
                                density = baseDensity.density,
                                fontScale =
                                    baseDensity.fontScale * uiState.chatTextSize.scale,
                            )
                        }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CompositionLocalProvider(LocalDensity provides scaledDensity) {
                            ChatContent(
                                content = uiState.content,
                                threadId = uiState.threadId,
                                showGroupSenders = isGroup,
                                bottomPadding = spacing.s,
                                initialFocusKey = focusMessageKey,
                                scrollToKey = if (searchOpen && searchQuery.isNotBlank()) activeMatchKey else null,
                                jumpToDateMillis = dateJumpMillis,
                                onJumpToDateConsumed = { dateJumpMillis = null },
                                highlightQuery = if (searchOpen) searchQuery.trim() else "",
                                autoScrollPaused = searchOpen,
                                batchSelectionMode = selectionMode,
                                selectedKeys = selectedKeys,
                                onToggleSelected = { key ->
                                    selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
                                },
                                selectingKey = selectingKey,
                                onSelectingKeyChange = { selectingKey = it },
                                onRefresh = viewModel::refresh,
                                onRetry = viewModel::retry,
                                onCopy = onCopy,
                                onCopyOtp = onCopyOtp,
                                onShare = { message -> shareMessage(context, message.body) },
                                onForward = { message ->
                                    forwardText = message.body
                                    forwardFromBatch = false
                                },
                                onReply = viewModel::startReply,
                                onDelete = { pendingDelete = it },
                                onDetails = { detailMessage = it },
                                starredKeys = uiState.starredKeys,
                                onToggleStar = viewModel::toggleStarred,
                                pinnedKeys = uiState.pinnedKeys,
                                onTogglePinned = viewModel::togglePinned,
                                firstUnreadKey = uiState.firstUnreadKey,
                            )
                        }
                    }
                }
            }
            if (dropTarget.isActive) {
                ChatDropOverlay(modifier = Modifier.matchParentSize())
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

    pendingBatchDelete?.let { batch ->
        ConfirmDialog(
            title = stringResource(R.string.chat_delete_many_title, batch.size),
            text = stringResource(R.string.chat_delete_message_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                pendingBatchDelete = null
                viewModel.deleteMessages(batch)
                clearBatchSelection()
            },
            onDismiss = { pendingBatchDelete = null },
            danger = true,
        )
    }

    if (confirmSpam) {
        ConfirmDialog(
            title = stringResource(R.string.chat_spam_confirm_title),
            text = stringResource(R.string.chat_spam_confirm_text),
            confirmLabel = stringResource(R.string.chat_spam_confirm_action),
            onConfirm = {
                confirmSpam = false
                viewModel.markAsSpam()
                scope.launch {
                    val result =
                        snackbarHostState.showSnackbar(
                            message = spamMovedText,
                            actionLabel = spamRulesAction,
                            duration = SnackbarDuration.Long,
                        )
                    if (result == SnackbarResult.ActionPerformed) onSpamRules()
                }
            },
            onDismiss = { confirmSpam = false },
            confirmTestTag = "chat_spam_confirm",
            dismissTestTag = "chat_spam_cancel",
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

    forwardText?.let { text ->
        LaunchedEffect(text) { viewModel.loadForwardTargets() }
        ForwardSheet(
            targets = uiState.forwardTargets,
            onPick = { target ->
                forwardText = null
                if (forwardFromBatch) {
                    forwardFromBatch = false
                    clearBatchSelection()
                }
                onForward(target, text)
            },
            onDismiss = {
                forwardText = null
                forwardFromBatch = false
            },
        )
    }

    if (datePickerOpen) {
        ChatDateJumpDialog(
            onPicked = { dayStartMillis ->
                datePickerOpen = false
                dateJumpMillis = dayStartMillis
            },
            onDismiss = { datePickerOpen = false },
        )
    }

    if (templatesOpen) {
        TemplatesSheet(
            templates = uiState.templates,
            onPick = { template ->
                viewModel.onDraftChange(
                    applyReplyTemplate(uiState.draft, applyTemplateVariables(template.text, uiState.title)),
                )
                templatesOpen = false
            },
            onDismiss = { templatesOpen = false },
        )
    }

    if (scheduleOpen) {
        ScheduleSheet(
            onPickAt = { sendAtMillis, repeat, repeatDays ->
                viewModel.scheduleDraftAt(sendAtMillis, repeat, repeatDays)
                scheduleOpen = false
            },
            onDismiss = { scheduleOpen = false },
        )
    }

    if (attachmentSheetOpen) {
        AttachmentSheet(
            onPhoto = {
                attachmentSheetOpen = false
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onCamera = {
                attachmentSheetOpen = false
                val file =
                    File(File(context.filesDir, MMS_DIR).apply { mkdirs() }, "photo_${System.currentTimeMillis()}.jpg")
                ignoreFailure {
                    val uri =
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.$MMS_FILE_PROVIDER_SUFFIX",
                            file,
                        )
                    pendingCameraUri = uri
                    takePicture.launch(uri)
                }
            },
            onVoice = {
                attachmentSheetOpen = false
                startVoiceRecording()
            },
            onContact = {
                attachmentSheetOpen = false
                if (hasPermission(context, Manifest.permission.READ_CONTACTS)) {
                    ignoreFailure {
                        contactPicker.launch(pickContactIntent(context))
                    }
                } else {
                    contactsPermission.launch(Manifest.permission.READ_CONTACTS)
                }
            },
            onFile = {
                attachmentSheetOpen = false
                filePicker.launch(arrayOf("*/*"))
            },
            onSubject = {
                attachmentSheetOpen = false
                subjectEditing = true
                viewModel.showSubjectField()
                focusSubjectRequested = true
            },
            onTemplates =
                if (uiState.templates.isNotEmpty()) {
                    {
                        attachmentSheetOpen = false
                        templatesOpen = true
                    }
                } else {
                    null
                },
            onSchedule =
                if (uiState.draft.isNotBlank() ||
                    uiState.attachments.isNotEmpty() ||
                    uiState.subject.isNotBlank()
                ) {
                    {
                        attachmentSheetOpen = false
                        scheduleOpen = true
                    }
                } else {
                    null
                },
            onDismiss = { attachmentSheetOpen = false },
        )
    }

    if (soundSheetOpen) {
        ChatSoundSheet(
            soundLabel = chatSoundLabel,
            hasCustomSound = uiState.chatSoundUri != null,
            vibration = uiState.chatVibration,
            hidePreview = uiState.chatHidePreview,
            autoReply = uiState.chatAutoReply,
            autoReplyText = uiState.chatAutoReplyText,
            muted = uiState.chatMuted,
            muteUntilMillis = uiState.chatMuteUntilMillis,
            onPickSound = {
                soundSheetOpen = false
                val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val intent =
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, soundPickerTitle)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        putExtra(
                            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                            uiState.chatSoundUri?.toUri() ?: defaultUri,
                        )
                        putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, defaultUri)
                    }
                ignoreFailure { soundPicker.launch(intent) }
            },
            onResetSound = { viewModel.setChatSound(null) },
            onVibrationChange = viewModel::setChatVibration,
            onHidePreviewChange = viewModel::setChatHidePreview,
            onAutoReplyChange = viewModel::setChatAutoReply,
            onEditAutoReplyText = {
                soundSheetOpen = false
                autoReplyTextDialogOpen = true
            },
            onMuteOff = {
                viewModel.setChatMuted(false)
                soundSheetOpen = false
            },
            onMuteFor = { duration ->
                viewModel.muteChatFor(duration)
                soundSheetOpen = false
            },
            onMuteForever = {
                viewModel.setChatMuted(true)
                soundSheetOpen = false
            },
            onDismiss = { soundSheetOpen = false },
        )
    }

    if (autoReplyTextDialogOpen) {
        ChatAutoReplyTextDialog(
            initial = uiState.chatAutoReplyText,
            onSave = { text ->
                autoReplyTextDialogOpen = false
                viewModel.setChatAutoReplyText(text)
            },
            onClear = {
                autoReplyTextDialogOpen = false
                viewModel.setChatAutoReplyText("")
            },
            onDismiss = { autoReplyTextDialogOpen = false },
        )
    }

    if (snoozeSheetOpen) {
        ConversationSnoozeSheet(
            onSnooze = { until ->
                viewModel.snoozeChatUntil(until)
                snoozeSheetOpen = false
                onBack()
            },
            onDismiss = { snoozeSheetOpen = false },
        )
    }

    if (reminderSheetOpen) {
        ReplyReminderSheet(
            onPick = { until ->
                uiState.threadId?.let { threadId ->
                    ReplyReminderScheduler.schedule(
                        context = context,
                        threadId = threadId,
                        address = uiState.address,
                        title = uiState.title,
                        triggerAtMillis = until,
                    )
                }
                reminderSheetOpen = false
            },
            onDismiss = { reminderSheetOpen = false },
        )
    }

    if (appLockSetupOpen) {
        // Замок на чат работает на PIN защиты приложения: если она ещё не включена,
        // предлагаем выбрать PIN, а после включения сразу запираем открытый диалог.
        PinSetupSheet(
            onConfirm = { pin ->
                appLockSetupOpen = false
                viewModel.enableAppLockAndLock(pin)
            },
            onDismiss = { appLockSetupOpen = false },
        )
    }
}

@Composable
private fun ChatTopBarHost(
    searchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    matchesCount: Int,
    currentIndex: Int,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onCloseSearch: () -> Unit,
    title: String,
    address: String,
    contactId: Long?,
    threadId: Long?,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSearchOpen: () -> Unit,
    onCopyNumber: () -> Unit,
    onMarkUnread: (() -> Unit)?,
    canSelectMessages: Boolean,
    onSelectMessages: () -> Unit,
    canRetryAllFailed: Boolean,
    onRetryAllFailed: () -> Unit,
    onPrintClick: (() -> Unit)?,
    onShareTranscriptClick: (() -> Unit)?,
    onExportChatClick: (() -> Unit)?,
    onGoToDate: (() -> Unit)?,
    onSpamClick: (() -> Unit)?,
    onSoundClick: (() -> Unit)?,
    onReminderClick: (() -> Unit)?,
    chatSnoozed: Boolean,
    onSnoozeClick: (() -> Unit)?,
    chatLocked: Boolean,
    onLockClick: (() -> Unit)?,
) {
    if (searchOpen) {
        ChatSearchTopBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            matchesCount = matchesCount,
            currentIndex = currentIndex,
            onPrev = onPrevMatch,
            onNext = onNextMatch,
            onClose = onCloseSearch,
        )
    } else {
        ChatTopBar(
            title = title,
            address = address,
            contactId = contactId,
            threadId = threadId,
            showBackButton = showBackButton,
            onBack = onBack,
            onSearch = onSearchOpen,
            onCopyNumber = onCopyNumber,
            onMarkUnread = onMarkUnread,
            canSelectMessages = canSelectMessages,
            onSelectMessages = onSelectMessages,
            canRetryAllFailed = canRetryAllFailed,
            onRetryAllFailed = onRetryAllFailed,
            onPrintClick = onPrintClick,
            onShareTranscriptClick = onShareTranscriptClick,
            onExportChatClick = onExportChatClick,
            onGoToDate = onGoToDate,
            onSpamClick = onSpamClick,
            onSoundClick = onSoundClick,
            onReminderClick = onReminderClick,
            chatSnoozed = chatSnoozed,
            onSnoozeClick = onSnoozeClick,
            chatLocked = chatLocked,
            onLockClick = onLockClick,
        )
    }
}

@Composable
private fun ChatContent(
    content: Loadable<List<Message>>,
    threadId: Long?,
    showGroupSenders: Boolean,
    bottomPadding: Dp,
    initialFocusKey: String?,
    scrollToKey: String?,
    jumpToDateMillis: Long?,
    onJumpToDateConsumed: () -> Unit,
    highlightQuery: String,
    autoScrollPaused: Boolean,
    batchSelectionMode: Boolean,
    selectedKeys: Set<String>,
    onToggleSelected: (String) -> Unit,
    selectingKey: String?,
    onSelectingKeyChange: (String?) -> Unit,
    onRefresh: () -> Unit,
    onRetry: (Message) -> Unit,
    onCopy: (Message) -> Unit,
    onCopyOtp: (String) -> Unit,
    onShare: (Message) -> Unit,
    onForward: (Message) -> Unit,
    onReply: (Message) -> Unit,
    onDelete: (Message) -> Unit,
    onDetails: (Message) -> Unit,
    starredKeys: Set<String>,
    onToggleStar: (Message) -> Unit,
    pinnedKeys: List<String>,
    onTogglePinned: (Message) -> Unit,
    firstUnreadKey: String?,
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
                initialFocusKey = initialFocusKey,
                scrollToKey = scrollToKey,
                jumpToDateMillis = jumpToDateMillis,
                onJumpToDateConsumed = onJumpToDateConsumed,
                highlightQuery = highlightQuery,
                autoScrollPaused = autoScrollPaused,
                batchSelectionMode = batchSelectionMode,
                selectedKeys = selectedKeys,
                onToggleSelected = onToggleSelected,
                selectingKey = selectingKey,
                onSelectingKeyChange = onSelectingKeyChange,
                onRetry = onRetry,
                onCopy = onCopy,
                onCopyOtp = onCopyOtp,
                onShare = onShare,
                onForward = onForward,
                onReply = onReply,
                onDelete = onDelete,
                onDetails = onDetails,
                starredKeys = starredKeys,
                onToggleStar = onToggleStar,
                pinnedKeys = pinnedKeys,
                onTogglePinned = onTogglePinned,
                firstUnreadKey = firstUnreadKey,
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
    focusRequester: FocusRequester?,
    scheduled: List<ScheduledMessage>,
    onCancelScheduled: (String) -> Unit,
    templateSuggestions: List<MessageTemplate>,
    onTemplateSuggestion: (MessageTemplate) -> Unit,
    attachments: List<MmsAttachmentDraft>,
    isAttaching: Boolean,
    onAddClick: () -> Unit,
    onMicClick: () -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    subject: String,
    subjectVisible: Boolean,
    subjectEditing: Boolean,
    onSubjectChange: (String) -> Unit,
    onHideSubject: () -> Unit,
    onSubjectEditingDone: () -> Unit,
    onSubjectChipClick: () -> Unit,
    subjectFocusRequester: FocusRequester?,
    replyTo: ReplyPreview?,
    onCancelReply: () -> Unit,
    recordingSeconds: Int?,
    onStopRecording: () -> Unit,
    onCancelRecording: () -> Unit,
) {
    var simSheetOpen by remember { mutableStateOf(false) }
    val badgeLabel = simBadgeLabel(sims = sims, chosenSimId = chosenSimId, defaultSimId = defaultSimId)
    val showTray =
        replyTo != null ||
            attachments.isNotEmpty() ||
            isAttaching ||
            subjectVisible ||
            scheduled.isNotEmpty() ||
            templateSuggestions.isNotEmpty()
    ReadingWidth {
        Column {
            if (recordingSeconds != null) {
                VoiceRecordingBar(
                    seconds = recordingSeconds,
                    onStop = onStopRecording,
                    onCancel = onCancelRecording,
                )
            } else {
                val tray: (@Composable () -> Unit)? =
                    if (showTray) {
                        {
                            ChatComposerTray(
                                replyTo = replyTo,
                                onCancelReply = onCancelReply,
                                attachments = attachments,
                                onRemoveAttachment = onRemoveAttachment,
                                subject = subject,
                                subjectEditing = subjectEditing,
                                onSubjectChange = onSubjectChange,
                                onSubjectEditingDone = onSubjectEditingDone,
                                onSubjectChipClick = onSubjectChipClick,
                                onHideSubject = onHideSubject,
                                subjectFocusRequester = subjectFocusRequester,
                                scheduled = scheduled,
                                onCancelScheduled = onCancelScheduled,
                                suggestions = templateSuggestions,
                                onSuggestion = onTemplateSuggestion,
                                isAttaching = isAttaching,
                            )
                        }
                    } else {
                        null
                    }
                MessageComposer(
                    draft = draft,
                    onDraftChange = onDraftChange,
                    onSend = onSend,
                    sending = sending,
                    focusRequester = focusRequester,
                    onAddClick = onAddClick,
                    onMicClick = onMicClick,
                    attachments = attachments,
                    isAttaching = isAttaching,
                    subject = subject,
                    tray = tray,
                    simBadgeLabel = badgeLabel,
                    onSimBadgeClick = { simSheetOpen = true },
                )
            }
        }
    }
    if (simSheetOpen && sims.size > 1) {
        SimPickerSheet(
            sims = sims,
            chosenSimId = chosenSimId,
            defaultSimId = defaultSimId,
            onSelect = { subscriptionId ->
                simSheetOpen = false
                onSelectSim(subscriptionId)
            },
            onDismiss = { simSheetOpen = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("CyclomaticComplexMethod") // Осознанно: шапка чата держит поиск, звонок, контакт и меню действий.
@Composable
private fun ChatTopBar(
    title: String,
    address: String?,
    contactId: Long?,
    threadId: Long?,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onCopyNumber: () -> Unit,
    onMarkUnread: (() -> Unit)?,
    canSelectMessages: Boolean,
    onSelectMessages: () -> Unit,
    canRetryAllFailed: Boolean,
    onRetryAllFailed: () -> Unit,
    onPrintClick: (() -> Unit)?,
    onShareTranscriptClick: (() -> Unit)?,
    onExportChatClick: (() -> Unit)?,
    onGoToDate: (() -> Unit)?,
    onSpamClick: (() -> Unit)?,
    onSoundClick: (() -> Unit)?,
    onReminderClick: (() -> Unit)?,
    chatSnoozed: Boolean,
    onSnoozeClick: (() -> Unit)?,
    chatLocked: Boolean,
    onLockClick: (() -> Unit)?,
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
                            onClick = onSearch,
                            modifier = Modifier.testTag("chat_search"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = stringResource(R.string.chat_search_a11y),
                            )
                        }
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
                                if (onSnoozeClick != null) {
                                    AppMenuItem(
                                        text =
                                            stringResource(
                                                if (chatSnoozed) {
                                                    R.string.chat_menu_unsnooze
                                                } else {
                                                    R.string.chat_menu_snooze
                                                },
                                            ),
                                        onClick = {
                                            menuOpen = false
                                            onSnoozeClick()
                                        },
                                        icon = Icons.Filled.Snooze,
                                        modifier = Modifier.testTag("chat_snooze_menu"),
                                    )
                                }
                                if (onReminderClick != null) {
                                    AppMenuItem(
                                        text = stringResource(R.string.chat_menu_reply_reminder),
                                        onClick = {
                                            menuOpen = false
                                            onReminderClick()
                                        },
                                        icon = Icons.Filled.Alarm,
                                        modifier = Modifier.testTag("chat_reply_reminder_menu"),
                                    )
                                }
                                if (onSoundClick != null) {
                                    AppMenuItem(
                                        text = stringResource(R.string.chat_menu_notifications),
                                        onClick = {
                                            menuOpen = false
                                            onSoundClick()
                                        },
                                        icon = Icons.Filled.Notifications,
                                        modifier = Modifier.testTag("chat_sound_menu"),
                                    )
                                }
                                if (onLockClick != null) {
                                    AppMenuItem(
                                        text =
                                            stringResource(
                                                if (chatLocked) R.string.chat_menu_unlock else R.string.chat_menu_lock,
                                            ),
                                        onClick = {
                                            menuOpen = false
                                            onLockClick()
                                        },
                                        icon = if (chatLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                        modifier = Modifier.testTag("chat_lock_menu"),
                                    )
                                }
                                if (onSpamClick != null) {
                                    AppMenuItem(
                                        text = stringResource(R.string.chat_menu_spam),
                                        onClick = {
                                            menuOpen = false
                                            onSpamClick()
                                        },
                                        icon = Icons.Filled.Report,
                                        modifier = Modifier.testTag("chat_spam_menu"),
                                    )
                                }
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
                                if (canRetryAllFailed) {
                                    AppMenuItem(
                                        text = stringResource(R.string.chat_retry_all_failed),
                                        onClick = {
                                            menuOpen = false
                                            onRetryAllFailed()
                                        },
                                        icon = Icons.Filled.Refresh,
                                    )
                                }
                                if (onGoToDate != null) {
                                    AppMenuItem(
                                        text = stringResource(R.string.chat_menu_go_to_date),
                                        onClick = {
                                            menuOpen = false
                                            onGoToDate()
                                        },
                                        icon = Icons.Filled.DateRange,
                                        modifier = Modifier.testTag("chat_go_to_date_menu"),
                                    )
                                }
                                if (onPrintClick != null) {
                                    AppMenuItem(
                                        text = stringResource(R.string.chat_menu_print),
                                        onClick = {
                                            menuOpen = false
                                            onPrintClick()
                                        },
                                        icon = Icons.Filled.Print,
                                        modifier = Modifier.testTag("chat_print_menu"),
                                    )
                                }
                                if (onShareTranscriptClick != null) {
                                    AppMenuItem(
                                        text = stringResource(R.string.chat_menu_share_text),
                                        onClick = {
                                            menuOpen = false
                                            onShareTranscriptClick()
                                        },
                                        icon = Icons.Filled.Share,
                                        modifier = Modifier.testTag("chat_share_menu"),
                                    )
                                }
                                if (onExportChatClick != null) {
                                    AppMenuItem(
                                        text = stringResource(R.string.chat_menu_export),
                                        onClick = {
                                            menuOpen = false
                                            onExportChatClick()
                                        },
                                        icon = Icons.Filled.FileDownload,
                                        modifier = Modifier.testTag("chat_export_menu"),
                                    )
                                }
                                if (canSelectMessages) {
                                    AppMenuItem(
                                        text = stringResource(R.string.chat_menu_select_messages),
                                        onClick = {
                                            menuOpen = false
                                            onSelectMessages()
                                        },
                                        icon = Icons.Filled.CheckCircle,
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

private data class ChatEventTexts(
    val notDefault: String,
    val permission: String,
    val generic: String,
    val deleteFailed: String,
    val failed: String,
    val attachFailed: String,
    val attachTooLarge: String,
    val attachTooMany: String,
)

private fun chatEventMessage(
    event: ChatEvent,
    texts: ChatEventTexts,
): String =
    when (event) {
        is ChatEvent.SendFailed ->
            when (event.reason) {
                SendFailureReason.NOT_DEFAULT_SMS_APP -> texts.notDefault
                SendFailureReason.PERMISSION_DENIED -> texts.permission
                SendFailureReason.TOO_LARGE -> texts.attachTooLarge
                else -> texts.generic
            }
        is ChatEvent.AttachmentRejected ->
            when (event.reason) {
                AttachmentRejectReason.TOO_LARGE -> texts.attachTooLarge
                AttachmentRejectReason.TOO_MANY -> texts.attachTooMany
                AttachmentRejectReason.FAILED -> texts.attachFailed
            }
        is ChatEvent.Failed -> texts.failed
        ChatEvent.MessageNotDeleted -> texts.deleteFailed
    }

@Composable
private fun ChatEventEffect(
    event: ChatEvent?,
    snackbarHostState: SnackbarHostState,
    onHandled: () -> Unit,
    onRetry: (Message) -> Unit,
) {
    val context = LocalContext.current
    val texts =
        ChatEventTexts(
            notDefault = stringResource(R.string.chat_send_failed_not_default),
            permission = stringResource(R.string.chat_send_failed_permission),
            generic = stringResource(R.string.chat_send_failed_generic),
            deleteFailed = stringResource(R.string.chat_delete_failed),
            failed = stringResource(R.string.chat_status_failed),
            attachFailed = stringResource(R.string.chat_attach_failed),
            attachTooLarge = stringResource(R.string.chat_attach_too_large),
            attachTooMany = stringResource(R.string.chat_attach_too_many),
        )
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
                val text = chatEventMessage(pending, texts)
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

@Suppress("CyclomaticComplexMethod") // Осознанно: лента держит автоскролл, пагинацию и поиск в одном состоянии.
@Composable
private fun ChatTimelineList(
    messages: List<Message>,
    threadId: Long?,
    showGroupSenders: Boolean,
    bottomPadding: Dp,
    initialFocusKey: String?,
    scrollToKey: String?,
    jumpToDateMillis: Long?,
    onJumpToDateConsumed: () -> Unit,
    highlightQuery: String,
    autoScrollPaused: Boolean,
    batchSelectionMode: Boolean,
    selectedKeys: Set<String>,
    onToggleSelected: (String) -> Unit,
    selectingKey: String?,
    onSelectingKeyChange: (String?) -> Unit,
    onRetry: (Message) -> Unit,
    onCopy: (Message) -> Unit,
    onCopyOtp: (String) -> Unit,
    onShare: (Message) -> Unit,
    onForward: (Message) -> Unit,
    onReply: (Message) -> Unit,
    onDelete: (Message) -> Unit,
    onDetails: (Message) -> Unit,
    starredKeys: Set<String>,
    onToggleStar: (Message) -> Unit,
    pinnedKeys: List<String>,
    onTogglePinned: (Message) -> Unit,
    firstUnreadKey: String?,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val today = LocalDate.now(zone)
    val todayLabel = stringResource(R.string.date_today)
    val yesterdayLabel = stringResource(R.string.date_yesterday)
    val scrollToLatestLabel = stringResource(R.string.chat_scroll_to_latest)
    val showOlderLabel = stringResource(R.string.chat_show_older)
    // Длинные ветки рисуются окном: сначала последние сообщения, более ранние — по кнопке.
    var visibleCount by remember(threadId) { mutableStateOf(PAGE_SIZE) }
    val visibleMessages =
        remember(messages, visibleCount) {
            if (messages.size <= visibleCount) messages else messages.takeLast(visibleCount)
        }
    val timeline = remember(visibleMessages, zone) { buildChatTimeline(visibleMessages, zone) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var initialScrollDone by remember(threadId) { mutableStateOf(false) }
    var previousCount by remember(threadId) { mutableStateOf(0) }
    var previousLastKey by remember(threadId) { mutableStateOf<String?>(null) }
    var unseenNew by remember(threadId) { mutableStateOf(false) }
    var pendingAnchorKey by remember(threadId) { mutableStateOf<String?>(null) }
    var pendingAnchorOffset by remember(threadId) { mutableStateOf(0) }
    var canScrollDown by remember(threadId) { mutableStateOf(false) }
    var autoScrolling by remember(threadId) { mutableStateOf(false) }
    val unreadLabel = stringResource(R.string.chat_unread_divider)
    val unreadKey = unreadAnchorKey(firstUnreadKey, initialFocusKey)
    val hasOlder = visibleMessages.size < messages.size
    val lastKey = timeline.lastOrNull()?.key

    LaunchedEffect(timeline.size, lastKey, threadId) {
        if (timeline.isEmpty()) {
            previousCount = 0
            return@LaunchedEffect
        }
        // Догрузка более ранней истории: это не новые сообщения внизу.
        if (pendingAnchorKey != null) {
            previousCount = timeline.size
            return@LaunchedEffect
        }
        val extra = if (hasOlder) 1 else 0
        val lastIndex = timeline.lastIndex
        if (!initialScrollDone || previousCount == 0) {
            // Первое непрочитанное старше окна в 60 сообщений: сначала догружаем ветку.
            if (needsOlderMessagesForUnread(timeline, messages, unreadKey, hasOlder)) {
                visibleCount = messages.size
                return@LaunchedEffect
            }
            scrollToInitialPosition(listState, timeline, initialFocusKey, unreadKey, extra)
            initialScrollDone = true
            previousCount = timeline.size
            previousLastKey = lastKey
            unseenNew = false
            return@LaunchedEffect
        }
        val previous = previousCount
        val visibleLast =
            listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: -1
        // В длинной ветке окно скользит: размер ленты может не измениться, а последний ключ — да.
        val appended = timeline.size > previous || (lastKey != null && lastKey != previousLastKey)
        val ownLast =
            appended && (timeline.lastOrNull() as? ChatTimelineItem.Bubble)?.message?.isOutgoing == true
        previousCount = timeline.size
        previousLastKey = lastKey
        if (!appended) return@LaunchedEffect
        if (autoScrollPaused) {
            unseenNew = true
            return@LaunchedEffect
        }
        if (shouldAutoScrollToLatest(previous, visibleLast, ownLast)) {
            unseenNew = false
            autoScrolling = true
            try {
                listState.animateScrollToItem(lastIndex + extra)
            } finally {
                autoScrolling = false
            }
        } else {
            // Пользователь читает историю: не дёргаем ленту, а показываем стрелку к последним.
            unseenNew = true
        }
    }
    // Догрузка более ранних сообщений: держим на месте сообщение, которое читали до подгрузки.
    LaunchedEffect(timeline.size, visibleCount) {
        val anchor = pendingAnchorKey ?: return@LaunchedEffect
        val index = timeline.indexOfFirst { item -> item.key == anchor }
        if (index >= 0) {
            val extra = if (visibleMessages.size < messages.size) 1 else 0
            listState.scrollToItem(index + extra, pendingAnchorOffset)
        }
        pendingAnchorKey = null
    }
    // Поиск в переписке: переход к активному совпадению по стрелкам.
    LaunchedEffect(scrollToKey) {
        val key = scrollToKey ?: return@LaunchedEffect
        if (!initialScrollDone) return@LaunchedEffect
        val index = timeline.indexOfFirst { item -> item is ChatTimelineItem.Bubble && item.message.stableKey == key }
        if (index >= 0) {
            val extra = if (visibleMessages.size < messages.size) 1 else 0
            listState.animateScrollToItem(index + extra)
        }
    }
    // «К дате»: показываем всю переписку и прокручиваем к первому сообщению выбранного дня.
    var pendingDateKey by remember(threadId) { mutableStateOf<String?>(null) }
    LaunchedEffect(jumpToDateMillis) {
        val dayStart = jumpToDateMillis ?: return@LaunchedEffect
        val key = jumpToDateKey(messages, dayStart) ?: return@LaunchedEffect
        visibleCount = messages.size
        pendingDateKey = key
        onJumpToDateConsumed()
    }
    LaunchedEffect(pendingDateKey, timeline.size) {
        val key = pendingDateKey ?: return@LaunchedEffect
        val index = timeline.indexOfFirst { item -> item is ChatTimelineItem.Bubble && item.message.stableKey == key }
        if (index >= 0) {
            val extra = if (visibleMessages.size < messages.size) 1 else 0
            listState.scrollToItem(index + extra)
            pendingDateKey = null
            unseenNew = false
        }
    }
    // Пользователь сам докрутил до низа — стрелка «к последним» больше не нужна.
    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollForward }.collect { canScroll ->
            canScrollDown = canScroll
            if (!canScroll) unseenNew = false
        }
    }
    BackHandler(enabled = selectingKey != null) { onSelectingKeyChange(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("chat_list"),
            contentPadding = PaddingValues(start = spacing.m, end = spacing.m, top = spacing.s, bottom = bottomPadding),
        ) {
            if (hasOlder) {
                item(key = LOAD_OLDER_KEY) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = spacing.xs),
                        contentAlignment = Alignment.Center,
                    ) {
                        TextButton(
                            onClick = {
                                val visibleItems = listState.layoutInfo.visibleItemsInfo
                                val anchor =
                                    visibleItems.firstOrNull { item -> item.key != LOAD_OLDER_KEY }
                                        ?: visibleItems.firstOrNull()
                                pendingAnchorKey = anchor?.key as? String
                                pendingAnchorOffset = anchor?.offset ?: 0
                                visibleCount = (visibleCount + PAGE_SIZE).coerceAtMost(messages.size)
                            },
                            modifier = Modifier.testTag("chat_show_older"),
                        ) {
                            Text(showOlderLabel)
                        }
                    }
                }
            }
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
                        Column {
                            if (key == unreadKey) UnreadDivider(text = unreadLabel)
                            MessageBubble(
                                message = message,
                                showSender = showGroupSenders,
                                selecting = selectingKey == key,
                                hasSelection = selectingKey != null,
                                onSelect = { onSelectingKeyChange(key) },
                                onExitSelection = { onSelectingKeyChange(null) },
                                onRetry = { onRetry(message) },
                                onCopy = { onCopy(message) },
                                onShare = { onShare(message) },
                                onForward = { onForward(message) },
                                onReply = { onReply(message) },
                                onDetails = { onDetails(message) },
                                onCopyOtp = onCopyOtp,
                                onDelete = { onDelete(message) },
                                starred = key in starredKeys,
                                onToggleStar = { onToggleStar(message) },
                                pinned = key in pinnedKeys,
                                onTogglePinned = { onTogglePinned(message) },
                                highlightQuery = highlightQuery,
                                batchSelectionMode = batchSelectionMode,
                                batchSelected = key in selectedKeys,
                                onToggleBatchSelect = { onToggleSelected(key) },
                                modifier = Modifier.padding(vertical = spacing.xs),
                            )
                        }
                    }
                }
            }
        }
        val showScrollDown =
            shouldShowScrollToLatest(
                canScrollDown = canScrollDown && !autoScrolling,
                hasNewBelow = unseenNew && !autoScrolling,
            )
        AnimatedVisibility(
            visible = showScrollDown,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = spacing.m, bottom = spacing.s),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            Box {
                SmallFloatingActionButton(
                    onClick = {
                        unseenNew = false
                        scope.launch {
                            autoScrolling = true
                            try {
                                listState.animateScrollToItem(timeline.lastIndex + if (hasOlder) 1 else 0)
                            } finally {
                                autoScrolling = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("chat_scroll_to_latest"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = scrollToLatestLabel,
                    )
                }
                if (unseenNew) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 3.dp, end = 3.dp)
                                .size(8.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                    )
                }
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

/** Системный список телефонов: выбранный контакт вернётся URI строки Data. */
private const val PAGE_SIZE = 60
private const val MMS_DIR = "mms"
private const val MMS_FILE_PROVIDER_SUFFIX = "mmsfiles"
private const val RECORDING_TICK_MS = 250L
private const val MILLIS_PER_SECOND = 1000L
private const val LOAD_OLDER_KEY = "load-older"
private const val SKELETON_ROWS = 4
private const val SKELETON_MIN_ALPHA = 0.35f
private const val SKELETON_MAX_ALPHA = 0.75f
private const val SKELETON_PULSE_MS = 800
private const val SKELETON_WIDE_FRACTION = 0.72f
private const val SKELETON_NARROW_FRACTION = 0.55f
private val SKELETON_HEIGHT = 56.dp
private val SKELETON_MAX_WIDTH = 420.dp
