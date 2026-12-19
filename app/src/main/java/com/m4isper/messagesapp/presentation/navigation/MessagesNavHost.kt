package com.m4isper.messagesapp.presentation.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.archive.ArchiveScreen
import com.m4isper.messagesapp.presentation.blocked.BlockedScreen
import com.m4isper.messagesapp.presentation.chat.ChatScreen
import com.m4isper.messagesapp.presentation.conversations.ConversationsScreen
import com.m4isper.messagesapp.presentation.intent.StartAction
import com.m4isper.messagesapp.presentation.intent.StartRequest
import com.m4isper.messagesapp.presentation.settings.SettingsScreen
import com.m4isper.messagesapp.ui.components.EmptyState
import kotlinx.serialization.Serializable

@Serializable
data object ConversationsKey : NavKey

@Serializable
data object ArchiveKey : NavKey

@Serializable
data object BlockedKey : NavKey

@Serializable
data object SettingsKey : NavKey

/** Диалог: существующая ветка ([threadId]) или новый номер ([address]). */
@Serializable
data class ChatKey(
    val threadId: Long? = null,
    val address: String? = null,
    val title: String = "",
    val contactId: Long? = null,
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

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun MessagesNavHost(
    modifier: Modifier = Modifier,
    startRequest: StartRequest? = null,
) {
    val backStack = rememberNavBackStack(ConversationsKey)
    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val directive =
        remember(windowAdaptiveInfo) {
            calculatePaneScaffoldDirective(windowAdaptiveInfo)
                .copy(horizontalPartitionSpacerSize = 0.dp)
        }
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>(directive = directive)
    val isMediumOrWider =
        windowAdaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
            WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
        )

    // Запуск из системы: тап по уведомлению или SENDTO из «Контактов».
    LaunchedEffect(startRequest?.id) {
        when (val action = startRequest?.action) {
            null, StartAction.List -> Unit
            is StartAction.OpenChat ->
                openChat(
                    backStack = backStack,
                    key =
                        ChatKey(
                            threadId = action.threadId,
                            address = action.address,
                            title = action.title,
                            contactId = action.contactId,
                        ),
                )
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        NavDisplay(
            modifier = Modifier.fillMaxSize(),
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
            sceneStrategies = listOf(listDetailStrategy),
            transitionSpec = { messagesTransitionSpec().invoke(this) },
            popTransitionSpec = { messagesPopTransitionSpec().invoke(this) },
            predictivePopTransitionSpec = { messagesPredictivePopTransitionSpec().invoke(this, it) },
            entryProvider =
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
                            onOpenChat = { threadId, address, title, contactId ->
                                backStack.add(
                                    ChatKey(
                                        threadId = threadId,
                                        address = address,
                                        title = title,
                                        contactId = contactId,
                                    ),
                                )
                            },
                            onNewChat = { address ->
                                backStack.add(ChatKey(threadId = null, address = address, title = address))
                            },
                            onOpenArchive = { backStack.add(ArchiveKey) },
                            onOpenBlocked = { backStack.add(BlockedKey) },
                            onOpenSettings = { backStack.add(SettingsKey) },
                        )
                    }
                    entry<ArchiveKey>(
                        metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                    ) {
                        ArchiveScreen(
                            onOpenChat = { threadId, address, title, contactId ->
                                backStack.add(
                                    ChatKey(
                                        threadId = threadId,
                                        address = address,
                                        title = title,
                                        contactId = contactId,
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
                    entry<SettingsKey>(
                        metadata = ListDetailSceneStrategy.detailPane(sceneKey = SCENE_CONVERSATIONS),
                    ) {
                        SettingsScreen(
                            onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                            showBackButton = !isMediumOrWider,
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
                            onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                            showBackButton = !isMediumOrWider,
                        )
                    }
                },
        )
    }
}
