package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.components.AppMenu
import com.m4isper.messagesapp.ui.components.AppMenuItem
import com.m4isper.messagesapp.ui.components.AppSearchField
import com.m4isper.messagesapp.ui.components.menuAnchorSemantics
import com.m4isper.messagesapp.ui.components.rememberAppMenuState
import com.m4isper.messagesapp.ui.theme.BrandIcon
import com.m4isper.messagesapp.ui.theme.BrandIcons

/**
 * Верхняя панель списка диалогов в одну строку с поисковым полем, как в «Контактах»:
 * настройки и overflow сидят в той же строке, что и поиск, отдельной строки
 * с названием приложения нет. В режиме поиска поле раскрывается, действия
 * убираются, у поля появляется стрелка назад для закрытия.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConversationsTopBar(
    searchQuery: String,
    isSearchMode: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchOpen: () -> Unit,
    onSearchClose: () -> Unit,
    onSettingsClick: () -> Unit,
    onArchiveClick: () -> Unit,
    onBlockedClick: () -> Unit,
    onStarredClick: () -> Unit,
    onLockedClick: () -> Unit,
    onSnoozedClick: () -> Unit = {},
    onMediaClick: () -> Unit = {},
    onTrashClick: () -> Unit = {},
    onSelectChats: () -> Unit = {},
    onMarkAllRead: () -> Unit = {},
    canMarkAllRead: Boolean = false,
    searchFocusRequest: Int = 0,
    collapse: HeaderCollapseState,
    modifier: Modifier = Modifier,
) {
    val menu = rememberAppMenuState()
    Column(
        modifier =
            modifier
                .testTag(if (isSearchMode) "home_search_row" else "home_top_bar")
                // Инсет статус-бара снаружи collapse-layout: панель сжимается до нуля,
                // но сам узел стоит ниже инсета, поэтому список под панелью не уезжает
                // в статус-бар.
                .statusBarsPadding()
                .collapsingHeader(collapse)
                .fillMaxWidth(),
    ) {
        AppSearchField(
            query = searchQuery,
            expanded = isSearchMode,
            onQueryChange = onSearchQueryChange,
            onExpandedChange = { shouldOpen -> if (shouldOpen) onSearchOpen() },
            onClose = onSearchClose,
            focusRequest = searchFocusRequest,
            // Поле несёт свой тег "search_field"; строка — отдельный семантический узел.
            trailing = {
                if (!isSearchMode) {
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier.testTag("settings_action"),
                    ) {
                        BrandIcon(
                            imageVector = BrandIcons.Settings,
                            contentDescription = stringResource(R.string.conversations_action_settings),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(
                        onClick = { menu.open() },
                        modifier =
                            Modifier
                                .menuAnchorSemantics(menu.expanded)
                                .testTag("more_actions_button"),
                    ) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.action_more),
                        )
                    }
                    AppMenu(
                        expanded = menu.expanded,
                        onDismissRequest = menu::close,
                    ) {
                        if (canMarkAllRead) {
                            AppMenuItem(
                                text = stringResource(R.string.conversations_menu_mark_all_read),
                                onClick = {
                                    menu.close()
                                    onMarkAllRead()
                                },
                                icon = Icons.Filled.DoneAll,
                                modifier = Modifier.testTag("mark_all_read_menu_item"),
                            )
                        }
                        AppMenuItem(
                            text = stringResource(R.string.conversations_menu_select_chats),
                            onClick = {
                                menu.close()
                                onSelectChats()
                            },
                            icon = Icons.Filled.CheckCircle,
                            modifier = Modifier.testTag("select_chats_menu_item"),
                        )
                        AppMenuItem(
                            text = stringResource(R.string.media_title),
                            onClick = {
                                menu.close()
                                onMediaClick()
                            },
                            icon = Icons.Filled.Image,
                            modifier = Modifier.testTag("media_menu_item"),
                        )
                        AppMenuItem(
                            text = stringResource(R.string.trash_title),
                            onClick = {
                                menu.close()
                                onTrashClick()
                            },
                            icon = Icons.Filled.DeleteSweep,
                            modifier = Modifier.testTag("trash_menu_item"),
                        )
                        AppMenuItem(
                            text = stringResource(R.string.archive_title),
                            onClick = {
                                menu.close()
                                onArchiveClick()
                            },
                            icon = Icons.Filled.Archive,
                            modifier = Modifier.testTag("archive_menu_item"),
                        )
                        AppMenuItem(
                            text = stringResource(R.string.locked_title),
                            onClick = {
                                menu.close()
                                onLockedClick()
                            },
                            icon = Icons.Filled.Lock,
                            modifier = Modifier.testTag("locked_menu_item"),
                        )
                        AppMenuItem(
                            text = stringResource(R.string.snoozed_title),
                            onClick = {
                                menu.close()
                                onSnoozedClick()
                            },
                            icon = Icons.Filled.Snooze,
                            modifier = Modifier.testTag("snoozed_menu_item"),
                        )
                        AppMenuItem(
                            text = stringResource(R.string.blocked_title),
                            onClick = {
                                menu.close()
                                onBlockedClick()
                            },
                            icon = Icons.Filled.Block,
                            modifier = Modifier.testTag("blocked_menu_item"),
                        )
                        AppMenuItem(
                            text = stringResource(R.string.starred_title),
                            onClick = {
                                menu.close()
                                onStarredClick()
                            },
                            icon = Icons.Filled.Star,
                            modifier = Modifier.testTag("starred_menu_item"),
                        )
                    }
                }
            },
        )
    }
}
