package com.m4isper.messagesapp.presentation.widget

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.components.Scaffold
import androidx.glance.appwidget.components.TitleBar
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.m4isper.messagesapp.R

/** Содержимое виджета: шапка, список последних диалогов, пустое состояние или нет доступа. */
@Composable
internal fun MessagesWidgetContent(
    state: MessagesWidgetState,
    strings: WidgetStrings,
    packageName: String,
    openApp: Intent,
    showTitleBar: Boolean,
) {
    Scaffold(
        backgroundColor = GlanceTheme.colors.widgetBackground,
        titleBar =
            if (showTitleBar) {
                {
                    TitleBar(
                        startIcon = ImageProvider(R.drawable.ic_stat_message),
                        title = strings.title,
                        // Шапка ведёт в приложение: из виджета есть путь ко всем диалогам.
                        modifier = GlanceModifier.clickable(actionStartActivity(openApp)),
                        actions = {
                            Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                                val unreadTotal =
                                    widgetUnreadTotal(
                                        (state as? MessagesWidgetState.Content)?.conversations.orEmpty(),
                                    )
                                if (unreadTotal > 0) {
                                    Box(
                                        modifier =
                                            GlanceModifier
                                                .padding(end = 4.dp)
                                                .size(28.dp)
                                                .cornerRadius(14.dp)
                                                .background(GlanceTheme.colors.primary)
                                                .semantics {
                                                    contentDescription =
                                                        strings.unreadTotal.format(unreadTotal)
                                                },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text =
                                                if (unreadTotal >
                                                    MAX_BADGE_COUNT
                                                ) {
                                                    "$MAX_BADGE_COUNT+"
                                                } else {
                                                    unreadTotal.toString()
                                                },
                                            style =
                                                TextStyle(
                                                    color = GlanceTheme.colors.onPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                        )
                                    }
                                    Box(
                                        modifier =
                                            GlanceModifier
                                                .size(40.dp)
                                                .clickable(actionRunCallback<MarkAllReadActionCallback>())
                                                .semantics { contentDescription = strings.markAllRead },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            provider = ImageProvider(R.drawable.ic_done_all),
                                            contentDescription = null,
                                            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
                                            modifier = GlanceModifier.size(20.dp),
                                        )
                                    }
                                }
                                Box(
                                    modifier =
                                        GlanceModifier
                                            .size(40.dp)
                                            .clickable(actionStartActivity(newMessageIntent(packageName)))
                                            .semantics { contentDescription = strings.newMessage },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_shortcut_message),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
                                        modifier = GlanceModifier.size(20.dp),
                                    )
                                }
                            }
                        },
                    )
                }
            } else {
                null
            },
    ) {
        when (state) {
            MessagesWidgetState.NoPermission ->
                WidgetMessage(
                    text = strings.noPermission,
                    hint = strings.noPermissionHint,
                    action = actionStartActivity(openApp),
                )

            MessagesWidgetState.Empty ->
                WidgetMessage(
                    text = strings.empty,
                    action = actionStartActivity(openApp),
                )

            MessagesWidgetState.Locked ->
                WidgetMessage(
                    text = strings.lockedTitle,
                    hint = strings.lockedHint,
                    action = actionStartActivity(openApp),
                )

            is MessagesWidgetState.Content ->
                WidgetConversationList(state.conversations, packageName, strings.markRead)
        }
    }
}

@Composable
private fun WidgetConversationList(
    conversations: List<WidgetConversation>,
    packageName: String,
    markReadLabel: String,
) {
    // Канонический скроллящийся список: содержимое обрезается по скруглению контейнера.
    Box(modifier = GlanceModifier.fillMaxSize().cornerRadius(16.dp)) {
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(conversations) { conversation ->
                WidgetConversationRow(conversation, packageName, markReadLabel)
            }
        }
    }
}

/**
 * Строка диалога в стиле списка приложения: аватар с инициалом, имя, последнее
 * сообщение, время и счётчик непрочитанных. Нажатие открывает переписку.
 * Геометрия канонического action list: карточка с отступом 12 dp, внутренние 12 dp,
 * радиус 16 dp; между карточками реальный зазор 4 dp (внешний Box без фона).
 */
@Composable
private fun WidgetConversationRow(
    conversation: WidgetConversation,
    packageName: String,
    markReadLabel: String,
) {
    val description =
        buildString {
            append(conversation.title)
            if (conversation.snippet.isNotBlank()) append(", ${conversation.snippet}")
        }
    // Внешний слой только съедает место: фон на нём не рисуется, иначе padding
    // окажется внутри карточки (в Glance фон и padding живут на одном view).
    Box(
        modifier =
            GlanceModifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        Box(
            modifier =
                GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(16.dp)
                    .background(GlanceTheme.colors.secondaryContainer),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                // Основная часть строки открывает чат; галочка «Прочитано» — отдельная кнопка.
                Row(
                    modifier =
                        GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(chatIntent(packageName, conversation)))
                            .semantics { contentDescription = description }
                            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    WidgetAvatar(conversation.initial)
                    Column(
                        modifier =
                            GlanceModifier
                                .defaultWeight()
                                .padding(start = 12.dp),
                    ) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Vertical.CenterVertically,
                        ) {
                            Text(
                                text = conversation.title,
                                style =
                                    TextStyle(
                                        fontWeight = FontWeight.Medium,
                                        color = GlanceTheme.colors.onSurface,
                                        fontSize = 14.sp,
                                    ),
                                maxLines = 1,
                                // Описание строки уже собрано выше: не читаем текст дважды.
                                modifier =
                                    GlanceModifier
                                        .defaultWeight()
                                        .semantics { contentDescription = "" },
                            )
                            Text(
                                text = conversation.timeText,
                                style =
                                    TextStyle(
                                        color =
                                            if (conversation.hasUnread) {
                                                GlanceTheme.colors.primary
                                            } else {
                                                GlanceTheme.colors.onSurfaceVariant
                                            },
                                        fontSize = 11.sp,
                                    ),
                                maxLines = 1,
                                modifier = GlanceModifier.semantics { contentDescription = "" },
                            )
                        }
                        if (conversation.snippet.isNotBlank()) {
                            Text(
                                text = conversation.snippet,
                                style =
                                    TextStyle(
                                        color = GlanceTheme.colors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                    ),
                                maxLines = 1,
                                modifier = GlanceModifier.semantics { contentDescription = "" },
                            )
                        }
                    }
                }
                if (conversation.hasUnread) {
                    Row(
                        modifier = GlanceModifier.padding(end = 8.dp),
                        verticalAlignment = Alignment.Vertical.CenterVertically,
                    ) {
                        WidgetUnreadBadge(conversation.unreadCount)
                        Box(
                            modifier =
                                GlanceModifier
                                    .size(32.dp)
                                    .cornerRadius(16.dp)
                                    .clickable(
                                        actionRunCallback<MarkReadActionCallback>(
                                            actionParametersOf(MarkReadParams.threadId to conversation.threadId),
                                        ),
                                    ).semantics { contentDescription = markReadLabel },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_done_all),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                                modifier = GlanceModifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetAvatar(initial: String) {
    Box(
        modifier =
            GlanceModifier
                .size(36.dp)
                .cornerRadius(18.dp)
                .background(GlanceTheme.colors.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style =
                TextStyle(
                    fontWeight = FontWeight.Bold,
                    color = GlanceTheme.colors.onPrimaryContainer,
                    fontSize = 14.sp,
                ),
            maxLines = 1,
        )
    }
}

@Composable
private fun WidgetUnreadBadge(count: Int) {
    val label = if (count > MAX_BADGE_COUNT) "$MAX_BADGE_COUNT+" else count.toString()
    // Отступ от текста — на внешнем слое: в Glance фон и padding живут на одном view.
    Box(modifier = GlanceModifier.padding(start = 8.dp)) {
        Box(
            modifier =
                GlanceModifier
                    .cornerRadius(10.dp)
                    .background(GlanceTheme.colors.primary)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style =
                    TextStyle(
                        fontWeight = FontWeight.Medium,
                        color = GlanceTheme.colors.onPrimary,
                        fontSize = 11.sp,
                    ),
                maxLines = 1,
            )
        }
    }
}

private const val MAX_BADGE_COUNT = 99
