package com.m4isper.messagesapp.presentation.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.NavigationBackHandler
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.archive.ArchiveRulesScreen
import com.m4isper.messagesapp.presentation.archive.ArchiveScreen
import com.m4isper.messagesapp.presentation.blocked.BlockedScreen
import com.m4isper.messagesapp.presentation.chat.ChatScreen
import com.m4isper.messagesapp.presentation.conversations.ConversationsScreen
import com.m4isper.messagesapp.presentation.export.ExportScreen
import com.m4isper.messagesapp.presentation.folders.ChatFoldersScreen
import com.m4isper.messagesapp.presentation.forward.ForwardRulesScreen
import com.m4isper.messagesapp.presentation.intent.StartAction
import com.m4isper.messagesapp.presentation.intent.StartRequest
import com.m4isper.messagesapp.presentation.locked.LockedScreen
import com.m4isper.messagesapp.presentation.media.MediaScreen
import com.m4isper.messagesapp.presentation.scheduled.ScheduledScreen
import com.m4isper.messagesapp.presentation.settings.BlockedWordsScreen
import com.m4isper.messagesapp.presentation.settings.LanguageScreen
import com.m4isper.messagesapp.presentation.settings.SettingsScreen
import com.m4isper.messagesapp.presentation.settings.SwipeActionsScreen
import com.m4isper.messagesapp.presentation.settings.TemplatesScreen
import com.m4isper.messagesapp.presentation.snooze.SnoozedScreen
import com.m4isper.messagesapp.presentation.spam.SpamRulesScreen
import com.m4isper.messagesapp.presentation.spam.SpamScreen
import com.m4isper.messagesapp.presentation.starred.StarredScreen
import com.m4isper.messagesapp.presentation.storage.StorageScreen
import com.m4isper.messagesapp.presentation.trash.TrashScreen
import com.m4isper.messagesapp.ui.components.EmptyState
import kotlinx.serialization.Serializable

@Serializable
data object ConversationsKey : NavKey

@Serializable
data object ArchiveKey : NavKey

@Serializable
data object ArchiveRulesKey : NavKey

@Serializable
data object ForwardRulesKey : NavKey

@Serializable
data object ChatFoldersKey : NavKey

@Serializable
data object LockedKey : NavKey

@Serializable
data object SnoozedKey : NavKey

@Serializable
data object MediaKey : NavKey

@Serializable
data object TrashKey : NavKey

@Serializable
data object BlockedKey : NavKey

@Serializable
data object StarredKey : NavKey

@Serializable
data object SettingsKey : NavKey

@Serializable
data object LanguageKey : NavKey

/** Экспорт переписок; [initialThreadId] — диалог, из меню которого открыли экспорт. */
@Serializable
data class ExportKey(
    val initialThreadId: Long? = null,
) : NavKey

@Serializable
data object StorageKey : NavKey

@Serializable
data object SwipeActionsKey : NavKey

@Serializable
data object TemplatesKey : NavKey

@Serializable
data object BlockedWordsKey : NavKey

@Serializable
data object ScheduledKey : NavKey

@Serializable
data object SpamKey : NavKey

@Serializable
data object SpamRulesKey : NavKey

/** Диалог: существующая ветка ([threadId]) или новый номер ([address]). */
@Serializable
data class ChatKey(
    val threadId: Long? = null,
    val address: String? = null,
    val title: String = "",
    val contactId: Long? = null,
    /** Групповая ветка: входящие пузыри подписываются именем отправителя. */
    val isGroup: Boolean = false,
    /** Пересланный текст, который нужно подмешать в черновик при открытии. */
    val prefill: String? = null,
    /** Сообщение из поиска: к нему лента прокрутится при открытии. */
    val focusMessageKey: String? = null,
    /** Дополнительные получатели разовой рассылки из «Нового сообщения». */
    val extraAddresses: List<String> = emptyList(),
) : NavKey

private const val SCENE_CONVERSATIONS = "conversations"

/**
 * Открыть диалог: на узком экране — push поверх списка, на широком
 * (список уже рядом) — замена текущей записи, чтобы стек не рос.
 */
internal fun openChat(
    backStack: MutableList<NavKey>,
    key: ChatKey,
) {
    if (backStack.lastOrNull() is ChatKey) {
        backStack[backStack.lastIndex] = key
    } else {
        backStack.add(key)
    }
}

/** Возвращает стек к списку диалогов, не плодя записи при повторных запусках из ярлыка. */
private fun resetToConversations(backStack: MutableList<NavKey>) {
    while (backStack.isNotEmpty() && backStack.last() != ConversationsKey) {
        backStack.removeAt(backStack.lastIndex)
    }
    if (backStack.isEmpty()) backStack.add(ConversationsKey)
}

/** Ярлык «Архив»: открывает архив поверх списка диалогов. */
private fun openArchive(backStack: MutableList<NavKey>) {
    if (backStack.lastOrNull() == ArchiveKey) return
    resetToConversations(backStack)
    backStack.add(ArchiveKey)
}

/** Ярлык «Избранное»: открывает избранные сообщения поверх списка диалогов. */
private fun openStarred(backStack: MutableList<NavKey>) {
    if (backStack.lastOrNull() == StarredKey) return
    resetToConversations(backStack)
    backStack.add(StarredKey)
}

/** Уведомление о резервной копии: настройки → «Хранилище». */
private fun openStorage(backStack: MutableList<NavKey>) {
    resetToConversations(backStack)
    backStack.add(SettingsKey)
    backStack.add(StorageKey)
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun MessagesNavHost(
    modifier: Modifier = Modifier,
    startRequest: StartRequest? = null,
    onRestartRequired: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(ConversationsKey)
    // Ярлык «Новое сообщение» или «Поделиться текстом»: запрос на лист, который экран забирает сам.
    var newMessageRequest by remember { mutableStateOf<Long?>(null) }
    var newMessagePrefill by remember { mutableStateOf<String?>(null) }
    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val directive =
        remember(windowAdaptiveInfo) {
            calculatePaneScaffoldDirective(windowAdaptiveInfo)
                .copy(horizontalPartitionSpacerSize = 0.dp)
        }
    // На широком экране back из детали должен вернуть заглушку «Выберите диалог»,
    // даже если в стеке только список и одна деталь: сцена тогда не меняет раскладку,
    // и поведение по умолчанию (PopUntilScaffoldValueChange) отдало бы back системе.
    val listDetailStrategy =
        rememberListDetailSceneStrategy<NavKey>(
            backNavigationBehavior = BackNavigationBehavior.PopLatest,
            directive = directive,
        )
    val isMediumOrWider =
        windowAdaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
            WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
        )

    // Запуск из системы: уведомление, ярлык, виджет или SENDTO из «Контактов».
    LaunchedEffect(startRequest?.id) {
        val request = startRequest ?: return@LaunchedEffect
        when (val action = request.action) {
            StartAction.List -> Unit
            StartAction.NewMessage -> {
                resetToConversations(backStack)
                newMessagePrefill = null
                newMessageRequest = request.id
            }
            is StartAction.ShareText -> {
                resetToConversations(backStack)
                newMessagePrefill = action.text
                newMessageRequest = request.id
            }
            StartAction.Archive -> openArchive(backStack)
            StartAction.Starred -> openStarred(backStack)
            StartAction.Storage -> openStorage(backStack)
            is StartAction.OpenChat -> {
                // Запуск из виджета, ярлыка или уведомления: под чатом всегда список,
                // а не экран, на котором приложение оставили в прошлый раз.
                resetToConversations(backStack)
                openChat(
                    backStack = backStack,
                    key =
                        ChatKey(
                            threadId = action.threadId,
                            address = action.address,
                            title = action.title,
                            contactId = action.contactId,
                            prefill = action.prefill,
                        ),
                )
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        val cardState = remember { PredictiveCardState() }
        val sceneDecorator = remember(cardState) { predictiveCardSceneDecorator(cardState) }
        val entryDecorators: List<NavEntryDecorator<NavKey>> =
            listOf(rememberSaveableStateHolderNavEntryDecorator())
        val navEntryProvider =
            entryProvider {
                entry<ConversationsKey>(
                    metadata =
                        ListDetailSceneStrategy.listPane(
                            sceneKey = SCENE_CONVERSATIONS,
                            detailPlaceholder = {
                                EmptyState(
                                    icon = Icons.AutoMirrored.Filled.Chat,
                                    title = stringResource(R.string.conversation_select_prompt),
                                )
                            },
                        ),
                ) {
                    ConversationsScreen(
                        onOpenChat = { threadId, address, title, contactId, isGroup ->
                            backStack.add(
                                ChatKey(
                                    threadId = threadId,
                                    address = address,
                                    title = title,
                                    contactId = contactId,
                                    isGroup = isGroup,
                                ),
                            )
                        },
                        onOpenSearchHit = { hit, conversation ->
                            val address = conversation?.primary?.address?.takeIf { it.isNotBlank() } ?: hit.address
                            val title =
                                conversation?.title?.takeIf { it.isNotBlank() }
                                    ?: hit.senderLabel.ifBlank { hit.address }
                            backStack.add(
                                ChatKey(
                                    threadId = hit.threadId,
                                    address = address,
                                    title = title,
                                    contactId = conversation?.primary?.contactId,
                                    isGroup = conversation?.isGroup ?: false,
                                    focusMessageKey = hit.messageKey,
                                ),
                            )
                        },
                        onNewChat = { addresses, prefill ->
                            val first = addresses.firstOrNull().orEmpty()
                            backStack.add(
                                ChatKey(
                                    threadId = null,
                                    address = first,
                                    title = addresses.joinToString(separator = ", "),
                                    extraAddresses = addresses.drop(1),
                                    prefill = prefill,
                                ),
                            )
                        },
                        onOpenArchive = { backStack.add(ArchiveKey) },
                        onOpenLocked = { backStack.add(LockedKey) },
                        onOpenSnoozed = { backStack.add(SnoozedKey) },
                        onOpenMedia = { backStack.add(MediaKey) },
                        onOpenTrash = { backStack.add(TrashKey) },
                        onOpenBlocked = { backStack.add(BlockedKey) },
                        onOpenStarred = { backStack.add(StarredKey) },
                        onOpenSettings = { backStack.add(SettingsKey) },
                        newMessageRequest = newMessageRequest,
                        newMessagePrefill = newMessagePrefill,
                        onNewMessageRequestHandled = { newMessageRequest = null },
                    )
                }
                entry<ArchiveKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    ArchiveScreen(
                        onOpenChat = { threadId, address, title, contactId, isGroup ->
                            backStack.add(
                                ChatKey(
                                    threadId = threadId,
                                    address = address,
                                    title = title,
                                    contactId = contactId,
                                    isGroup = isGroup,
                                ),
                            )
                        },
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<LockedKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    LockedScreen(
                        onOpenChat = { threadId, address, title, contactId, isGroup ->
                            backStack.add(
                                ChatKey(
                                    threadId = threadId,
                                    address = address,
                                    title = title,
                                    contactId = contactId,
                                    isGroup = isGroup,
                                ),
                            )
                        },
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<MediaKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    MediaScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<TrashKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    TrashScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<SnoozedKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    SnoozedScreen(
                        onOpenChat = { threadId, address, title, contactId, isGroup ->
                            backStack.add(
                                ChatKey(
                                    threadId = threadId,
                                    address = address,
                                    title = title,
                                    contactId = contactId,
                                    isGroup = isGroup,
                                ),
                            )
                        },
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<BlockedKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    BlockedScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<StarredKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    StarredScreen(
                        onOpenChat = { hit ->
                            backStack.add(
                                ChatKey(
                                    threadId = hit.threadId,
                                    address = hit.address,
                                    title = hit.senderLabel.ifBlank { hit.address },
                                    focusMessageKey = hit.messageKey,
                                ),
                            )
                        },
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<SettingsKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    SettingsScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                        onLanguageClicked = { backStack.add(LanguageKey) },
                        onSwipeActionsClicked = { backStack.add(SwipeActionsKey) },
                        onTemplatesClicked = { backStack.add(TemplatesKey) },
                        onBlockedWordsClicked = { backStack.add(BlockedWordsKey) },
                        onScheduledClicked = { backStack.add(ScheduledKey) },
                        onSpamClicked = { backStack.add(SpamKey) },
                        onArchiveRulesClicked = { backStack.add(ArchiveRulesKey) },
                        onForwardRulesClicked = { backStack.add(ForwardRulesKey) },
                        onChatFoldersClicked = { backStack.add(ChatFoldersKey) },
                        onExportClicked = { backStack.add(ExportKey()) },
                        onStorageClicked = { backStack.add(StorageKey) },
                    )
                }
                entry<StorageKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    StorageScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<ExportKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) { key ->
                    ExportScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                        initialThreadId = key.initialThreadId,
                    )
                }
                entry<SpamKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    SpamScreen(
                        onOpenChat = { threadId, address, title, contactId, isGroup ->
                            backStack.add(
                                ChatKey(
                                    threadId = threadId,
                                    address = address,
                                    title = title,
                                    contactId = contactId,
                                    isGroup = isGroup,
                                ),
                            )
                        },
                        onRulesClick = { backStack.add(SpamRulesKey) },
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<SpamRulesKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    SpamRulesScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<ArchiveRulesKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    ArchiveRulesScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<ChatFoldersKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    ChatFoldersScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<ForwardRulesKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    ForwardRulesScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<ScheduledKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    ScheduledScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<TemplatesKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    TemplatesScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<BlockedWordsKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    BlockedWordsScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<SwipeActionsKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    SwipeActionsScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
                entry<LanguageKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) {
                    LanguageScreen(
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                        onRestartRequired = onRestartRequired,
                    )
                }
                entry<ChatKey>(
                    metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                ) { key ->
                    ChatScreen(
                        threadId = key.threadId,
                        address = key.address,
                        title = key.title,
                        contactId = key.contactId,
                        isGroup = key.isGroup,
                        prefill = key.prefill,
                        focusMessageKey = key.focusMessageKey,
                        extraAddresses = key.extraAddresses,
                        onForward = { target, body ->
                            openChat(
                                backStack = backStack,
                                key =
                                    ChatKey(
                                        threadId = target.threadId,
                                        address = target.primary?.address.orEmpty(),
                                        title = target.title,
                                        contactId = target.primary?.contactId,
                                        isGroup = target.isGroup,
                                        prefill = body,
                                        // Групповой диалог: пересылка уходит всем участникам.
                                        extraAddresses =
                                            target.participants
                                                .drop(1)
                                                .map { participant -> participant.address }
                                                .filter { address -> address.isNotBlank() },
                                    ),
                            )
                        },
                        onSpamRules = { backStack.add(SpamRulesKey) },
                        onExportChat = { exportThreadId ->
                            backStack.add(ExportKey(initialThreadId = exportThreadId))
                        },
                        onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                        showBackButton = !isMediumOrWider,
                    )
                }
            }
        val entries =
            rememberDecoratedNavEntries(
                backStack = backStack,
                entryDecorators = entryDecorators,
                entryProvider = navEntryProvider,
            )
        val sceneState =
            rememberSceneState(
                entries = entries,
                sceneStrategies = listOf(listDetailStrategy),
                sceneDecoratorStrategies = listOf(sceneDecorator),
                onBack = { backStack.removeLastOrNull() },
            )
        val navigationEventState = rememberNavigationEventState(sceneState)
        NavigationBackHandler(
            sceneState = sceneState,
            state = navigationEventState,
            onBackCancelled = { cardState.requestRelease(CardRelease.CANCEL) },
            onBackCompleted = {
                cardState.requestRelease(CardRelease.COMMIT)
                backStack.removeLastOrNull()
            },
        )
        PredictiveCardEffect(sceneState, navigationEventState, cardState)
        NavDisplay(
            sceneState = sceneState,
            navigationEventState = navigationEventState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { messagesTransitionSpec().invoke(this) },
            popTransitionSpec = { messagesPopTransitionSpec().invoke(this) },
            predictivePopTransitionSpec = { messagesPredictivePopTransitionSpec().invoke(this, it) },
        )
    }
}
