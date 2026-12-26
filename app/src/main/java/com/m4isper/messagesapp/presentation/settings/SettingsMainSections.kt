package com.m4isper.messagesapp.presentation.settings

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Quickreply
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import com.m4isper.messagesapp.BuildConfig
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.security.biometricsAvailable
import com.m4isper.messagesapp.presentation.settings.components.SettingsActionRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoiceRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsInfo
import com.m4isper.messagesapp.presentation.settings.components.SettingsNote
import com.m4isper.messagesapp.presentation.settings.components.SettingsSubheading
import com.m4isper.messagesapp.presentation.settings.components.SettingsSwitch
import com.m4isper.messagesapp.ui.components.SwipeActions
import com.m4isper.messagesapp.ui.components.labelRes
import com.m4isper.messagesapp.ui.components.sides

/** Нижний лист выбора значения: один лист за раз. */
internal enum class SettingsSheet {
    THEME,
    ACCENT,
    DEFAULT_SIM,
    REMINDER,
    LOCK_TIMEOUT,
    CHAT_TEXT_SIZE,
    RETENTION,
    AUTO_BACKUP,
    MMS_QUALITY,
}

/** Колбэки навигации из настроек в соседние экраны приложения. */
internal data class SettingsNavActions(
    val onLanguageClicked: () -> Unit = {},
    val onSwipeActionsClicked: () -> Unit = {},
    val onTemplatesClicked: () -> Unit = {},
    val onBlockedWordsClicked: () -> Unit = {},
    val onScheduledClicked: () -> Unit = {},
    val onSpamClicked: () -> Unit = {},
    val onArchiveRulesClicked: () -> Unit = {},
    val onForwardRulesClicked: () -> Unit = {},
    val onChatFoldersClicked: () -> Unit = {},
    val onExportClicked: () -> Unit = {},
    val onStorageClicked: () -> Unit = {},
)

/** Действия строк главного экрана: листы выбора, подэкраны и диалоги. */
internal data class SettingsMainHandlers(
    val onOpenSheet: (SettingsSheet) -> Unit,
    val onOpenSubScreen: (SettingsSubScreen) -> Unit,
    val onAppLockClick: () -> Unit,
    val onChangePinClick: () -> Unit,
    val onSignatureTextClick: () -> Unit,
    val onImportClick: () -> Unit,
    val onPickSimSound: (SimInfo) -> Unit,
    val onAddWidgetClick: () -> Unit,
)

@Suppress("LongParameterList") // Осознанно: каталог собирается из состояния экрана и колбэков.
@Composable
internal fun buildMainSettingsSections(
    context: Context,
    settings: AppSettings,
    security: AppSecurity,
    sims: List<SimInfo>,
    viewModel: SettingsViewModel,
    actions: SettingsNavActions,
    handlers: SettingsMainHandlers,
): List<SettingsSectionSpec> =
    buildList {
        add(
            SettingsSectionSpec(
                "chats",
                stringResource(R.string.settings_section_messages),
                chatsRows(context, settings, viewModel, actions, handlers),
            ),
        )
        add(
            SettingsSectionSpec(
                "notifications",
                stringResource(R.string.settings_section_notifications),
                notificationsRows(context, settings, viewModel, handlers),
            ),
        )
        add(
            SettingsSectionSpec(
                "rules",
                stringResource(R.string.settings_section_rules),
                rulesRows(settings, viewModel, actions, handlers),
            ),
        )
        add(
            SettingsSectionSpec(
                "security",
                stringResource(R.string.settings_section_security),
                securityRows(context, security, viewModel, handlers),
            ),
        )
        add(
            SettingsSectionSpec(
                "storage",
                stringResource(R.string.settings_section_storage),
                storageRows(settings, viewModel, actions, handlers),
            ),
        )
        add(
            SettingsSectionSpec(
                "appearance",
                stringResource(R.string.settings_section_appearance),
                appearanceRows(settings, viewModel, actions, handlers),
            ),
        )
        if (sims.size > 1) {
            add(
                SettingsSectionSpec(
                    "sims",
                    stringResource(R.string.settings_section_sim),
                    simRows(settings, sims, viewModel, handlers),
                ),
            )
        }
        add(SettingsSectionSpec("about", stringResource(R.string.settings_section_about), aboutRows(handlers)))
    }

@Composable
private fun appearanceRows(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    actions: SettingsNavActions,
    handlers: SettingsMainHandlers,
): List<SettingsRowSpec> {
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val darkTheme = settings.themeMode.isDark(isSystemInDarkTheme())
    return listOf(
        SettingsRowSpec(
            key = "theme",
            title = stringResource(R.string.settings_theme_title),
            testTag = "settings_theme",
            keywords = "appearance theme dark light system wallpaper",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.Palette,
                title = stringResource(R.string.settings_theme_title),
                value = stringResource(settings.themeMode.labelRes()),
                onClick = { handlers.onOpenSheet(SettingsSheet.THEME) },
                testTag = "settings_theme",
            )
        },
        SettingsRowSpec(
            key = "dynamic_color",
            title = stringResource(R.string.settings_dynamic_color_title),
            subtitle = stringResource(R.string.settings_dynamic_color_summary),
            testTag = "dynamic_color_switch",
            keywords = "material you wallpaper colors android 12",
            visible = dynamicSupported,
        ) {
            SettingsSwitch(
                icon = Icons.Filled.ColorLens,
                label = stringResource(R.string.settings_dynamic_color_title),
                description = stringResource(R.string.settings_dynamic_color_summary),
                checked = settings.dynamicColor,
                onCheckedChange = viewModel::setDynamicColor,
                testTag = "dynamic_color_switch",
            )
        },
        SettingsRowSpec(
            key = "amoled",
            title = stringResource(R.string.settings_amoled_title),
            subtitle = stringResource(R.string.settings_amoled_summary),
            testTag = "amoled_black_switch",
            keywords = "amoled black dark theme background",
            visible = darkTheme,
        ) {
            SettingsSwitch(
                icon = Icons.Filled.DarkMode,
                label = stringResource(R.string.settings_amoled_title),
                description = stringResource(R.string.settings_amoled_summary),
                checked = settings.amoledBlack,
                onCheckedChange = viewModel::setAmoledBlack,
                testTag = "amoled_black_switch",
            )
        },
        SettingsRowSpec(
            key = "accent",
            title = stringResource(R.string.settings_accent_title),
            testTag = "settings_accent",
            keywords = "accent color palette teal brand",
            visible = !settings.dynamicColor || !dynamicSupported,
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.Brush,
                title = stringResource(R.string.settings_accent_title),
                value = stringResource(settings.accentColor.labelRes()),
                onClick = { handlers.onOpenSheet(SettingsSheet.ACCENT) },
                testTag = "settings_accent",
            )
        },
        SettingsRowSpec(
            key = "language",
            title = stringResource(R.string.settings_language),
            testTag = "settings_language",
            keywords = "language locale translation",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.Language,
                title = stringResource(R.string.settings_language),
                value =
                    if (settings.appLanguage.isEmpty()) {
                        stringResource(R.string.settings_language_system)
                    } else {
                        languageNativeName(settings.appLanguage)
                    },
                onClick = actions.onLanguageClicked,
                testTag = "settings_language",
            )
        },
        SettingsRowSpec(
            key = "text_size",
            title = stringResource(R.string.settings_chat_text_size_title),
            testTag = "settings_chat_text_size",
            keywords = "font size text chat accessibility",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.FormatSize,
                title = stringResource(R.string.settings_chat_text_size_title),
                value = stringResource(settings.chatTextSize.labelRes()),
                onClick = { handlers.onOpenSheet(SettingsSheet.CHAT_TEXT_SIZE) },
                testTag = "settings_chat_text_size",
            )
        },
    )
}

@Composable
private fun chatsRows(
    context: Context,
    settings: AppSettings,
    viewModel: SettingsViewModel,
    actions: SettingsNavActions,
    handlers: SettingsMainHandlers,
): List<SettingsRowSpec> {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipeSides =
        remember(settings.swipeStartAction, settings.swipeEndAction, rtl) {
            SwipeActions(start = settings.swipeStartAction, end = settings.swipeEndAction).sides(rtl)
        }
    val widgetSupported = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
    return listOf(
        SettingsRowSpec(
            key = "swipe_actions",
            title = stringResource(R.string.settings_swipe_actions),
            testTag = "settings_swipe_actions",
            keywords = "swipe actions gestures list archive delete",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.SwapHoriz,
                title = stringResource(R.string.settings_swipe_actions),
                value =
                    stringResource(
                        R.string.settings_swipe_summary,
                        stringResource(swipeSides.right.labelRes()),
                        stringResource(swipeSides.left.labelRes()),
                    ),
                onClick = actions.onSwipeActionsClicked,
                testTag = "settings_swipe_actions",
            )
        },
        SettingsRowSpec(
            key = "chat_folders",
            title = stringResource(R.string.settings_chat_folders_title),
            subtitle = stringResource(R.string.settings_chat_folders_summary),
            testTag = "settings_chat_folders",
            keywords = "folders chats tabs organize",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Folder,
                title = stringResource(R.string.settings_chat_folders_title),
                subtitle = stringResource(R.string.settings_chat_folders_summary),
                onClick = actions.onChatFoldersClicked,
                testTag = "settings_chat_folders",
            )
        },
        SettingsRowSpec(
            key = "signature",
            title = stringResource(R.string.settings_signature_title),
            subtitle = stringResource(R.string.settings_signature_summary),
            testTag = "settings_signature",
            keywords = "signature auto reply resend outgoing text",
        ) {
            SettingsSwitch(
                icon = Icons.Filled.Edit,
                label = stringResource(R.string.settings_signature_title),
                description = stringResource(R.string.settings_signature_summary),
                checked = settings.signatureEnabled,
                onCheckedChange = viewModel::setSignatureEnabled,
                testTag = "settings_signature",
            )
        },
        SettingsRowSpec(
            key = "signature_text",
            title = stringResource(R.string.settings_signature_text_title),
            testTag = "settings_signature_text",
            keywords = "signature text",
            visible = settings.signatureEnabled,
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Edit,
                title = stringResource(R.string.settings_signature_text_title),
                subtitle =
                    settings.signatureText.ifBlank {
                        stringResource(R.string.settings_signature_text_empty)
                    },
                onClick = handlers.onSignatureTextClick,
                testTag = "settings_signature_text",
            )
        },
        SettingsRowSpec(
            key = "quick_replies",
            title = stringResource(R.string.settings_templates_title),
            subtitle = stringResource(R.string.settings_templates_summary),
            testTag = "settings_templates",
            keywords = "quick replies templates canned responses",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Quickreply,
                title = stringResource(R.string.settings_templates_title),
                subtitle = stringResource(R.string.settings_templates_summary),
                onClick = actions.onTemplatesClicked,
                testTag = "settings_templates",
            )
        },
        SettingsRowSpec(
            key = "scheduled_messages",
            title = stringResource(R.string.settings_scheduled_title),
            subtitle = stringResource(R.string.settings_scheduled_summary),
            testTag = "settings_scheduled",
            keywords = "scheduled messages send later pending",
        ) {
            SettingsActionRow(
                icon = Icons.AutoMirrored.Filled.ScheduleSend,
                title = stringResource(R.string.settings_scheduled_title),
                subtitle = stringResource(R.string.settings_scheduled_summary),
                onClick = actions.onScheduledClicked,
                testTag = "settings_scheduled",
            )
        },
        SettingsRowSpec(
            key = "add_widget",
            title = stringResource(R.string.settings_add_widget_title),
            subtitle = stringResource(R.string.settings_add_widget_summary),
            testTag = "settings_add_widget",
            keywords = "widget home screen conversations shortcut",
            visible = widgetSupported,
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Widgets,
                title = stringResource(R.string.settings_add_widget_title),
                subtitle = stringResource(R.string.settings_add_widget_summary),
                onClick = handlers.onAddWidgetClick,
                testTag = "settings_add_widget",
            )
        },
    )
}

@Composable
private fun notificationsRows(
    context: Context,
    settings: AppSettings,
    viewModel: SettingsViewModel,
    handlers: SettingsMainHandlers,
): List<SettingsRowSpec> {
    val notificationsOn = settings.notificationsEnabled
    return listOf(
        SettingsRowSpec(
            key = "notifications_enabled",
            title = stringResource(R.string.settings_notifications_title),
            subtitle = stringResource(R.string.settings_notifications_summary),
            testTag = "notifications_switch",
            keywords = "incoming notifications sms mms quick reply enable disable",
        ) {
            SettingsSwitch(
                icon = Icons.Filled.Notifications,
                label = stringResource(R.string.settings_notifications_title),
                description = stringResource(R.string.settings_notifications_summary),
                checked = notificationsOn,
                onCheckedChange = { enabled ->
                    viewModel.setNotificationsEnabled(enabled)
                    // Выключили — убираем уже показанные уведомления из шторки.
                    if (!enabled) IncomingSmsNotifier.cancelAll(context)
                },
                testTag = "notifications_switch",
            )
        },
        SettingsRowSpec(
            key = "notifications_off_hint",
            title = "",
            testTag = "notifications_off_hint",
            visible = !notificationsOn,
            searchable = false,
        ) {
            SettingsNote(
                text = stringResource(R.string.settings_notifications_off_hint),
                modifier = Modifier.testTag("notifications_off_hint"),
            )
        },
        SettingsRowSpec(
            key = "quiet_hours",
            title = stringResource(R.string.settings_quiet_hours_title),
            subtitle = stringResource(R.string.settings_quiet_hours_summary),
            testTag = "settings_quiet_hours",
            keywords = "quiet hours night schedule start end weekend skip pinned starred sound vibration",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.NotificationsOff,
                title = stringResource(R.string.settings_quiet_hours_title),
                value = quietHoursSummary(settings),
                onClick = { handlers.onOpenSubScreen(SettingsSubScreen.QUIET_HOURS) },
                testTag = "settings_quiet_hours",
                enabled = notificationsOn,
            )
        },
        SettingsRowSpec(
            key = "unread_reminder",
            title = stringResource(R.string.settings_reminder_title),
            testTag = "settings_reminder",
            keywords = "unread reminder repeat minutes nudge",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.Schedule,
                title = stringResource(R.string.settings_reminder_title),
                value = reminderLabel(settings.unreadReminderMinutes),
                onClick = { handlers.onOpenSheet(SettingsSheet.REMINDER) },
                testTag = "settings_reminder",
                enabled = notificationsOn,
            )
        },
        SettingsRowSpec(
            key = "system_notification_settings",
            title = stringResource(R.string.settings_notification_channel),
            subtitle = stringResource(R.string.settings_notification_channel_summary),
            testTag = "settings_notification_channel",
            keywords = "system notification settings sound vibration do not disturb channel",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Tune,
                title = stringResource(R.string.settings_notification_channel),
                subtitle = stringResource(R.string.settings_notification_channel_summary),
                onClick = { openNotificationSettings(context) },
                testTag = "settings_notification_channel",
                trailingIcon = Icons.Filled.OpenInNew,
            )
        },
        SettingsRowSpec(
            key = "bubbles",
            title = stringResource(R.string.settings_bubbles_title),
            subtitle = stringResource(R.string.settings_bubbles_summary),
            testTag = "settings_bubbles",
            keywords = "bubbles floating chat heads system",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.ChatBubble,
                title = stringResource(R.string.settings_bubbles_title),
                subtitle = stringResource(R.string.settings_bubbles_summary),
                onClick = { openBubbleSettings(context) },
                testTag = "settings_bubbles",
                trailingIcon = Icons.Filled.OpenInNew,
            )
        },
    )
}

@Composable
private fun rulesRows(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    actions: SettingsNavActions,
    handlers: SettingsMainHandlers,
): List<SettingsRowSpec> =
    listOf(
        SettingsRowSpec(
            key = "auto_reply",
            title = stringResource(R.string.settings_auto_reply_title),
            subtitle = stringResource(R.string.settings_auto_reply_summary),
            testTag = "settings_auto_reply",
            keywords = "auto reply text contacts only start end schedule automatic responder",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.Quickreply,
                title = stringResource(R.string.settings_auto_reply_title),
                value = autoReplySummary(settings),
                onClick = { handlers.onOpenSubScreen(SettingsSubScreen.AUTO_REPLY) },
                testTag = "settings_auto_reply",
            )
        },
        SettingsRowSpec(
            key = "auto_retry",
            title = stringResource(R.string.settings_auto_retry_title),
            subtitle = stringResource(R.string.settings_auto_retry_summary),
            testTag = "settings_auto_retry",
            keywords = "retry resend failed sends sms mms",
        ) {
            SettingsSwitch(
                icon = Icons.Filled.Refresh,
                label = stringResource(R.string.settings_auto_retry_title),
                description = stringResource(R.string.settings_auto_retry_summary),
                checked = settings.autoRetryFailed,
                onCheckedChange = viewModel::setAutoRetryFailed,
                testTag = "settings_auto_retry",
            )
        },
        SettingsRowSpec(
            key = "blocked_words",
            title = stringResource(R.string.settings_blocked_words),
            subtitle = stringResource(R.string.settings_blocked_words_summary),
            testTag = "settings_blocked_words",
            keywords = "blocked words filter hide messages",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Block,
                title = stringResource(R.string.settings_blocked_words),
                subtitle = stringResource(R.string.settings_blocked_words_summary),
                onClick = actions.onBlockedWordsClicked,
                testTag = "settings_blocked_words",
            )
        },
        SettingsRowSpec(
            key = "spam",
            title = stringResource(R.string.settings_spam_title),
            subtitle = stringResource(R.string.settings_spam_summary),
            testTag = "settings_spam",
            keywords = "spam folder filter rules junk",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Report,
                title = stringResource(R.string.settings_spam_title),
                subtitle = stringResource(R.string.settings_spam_summary),
                onClick = actions.onSpamClicked,
                testTag = "settings_spam",
            )
        },
        SettingsRowSpec(
            key = "archive_rules",
            title = stringResource(R.string.settings_archive_rules_title),
            subtitle = stringResource(R.string.settings_archive_rules_summary),
            testTag = "settings_archive_rules",
            keywords = "archive rules mask keyword auto archive",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Archive,
                title = stringResource(R.string.settings_archive_rules_title),
                subtitle = stringResource(R.string.settings_archive_rules_summary),
                onClick = actions.onArchiveRulesClicked,
                testTag = "settings_archive_rules",
            )
        },
        SettingsRowSpec(
            key = "forward_rules",
            title = stringResource(R.string.settings_forward_rules_title),
            subtitle = stringResource(R.string.settings_forward_rules_summary),
            testTag = "settings_forward_rules",
            keywords = "forwarding rules number word forward",
        ) {
            SettingsActionRow(
                icon = Icons.AutoMirrored.Filled.Forward,
                title = stringResource(R.string.settings_forward_rules_title),
                subtitle = stringResource(R.string.settings_forward_rules_summary),
                onClick = actions.onForwardRulesClicked,
                testTag = "settings_forward_rules",
            )
        },
    )

@Composable
private fun securityRows(
    context: Context,
    security: AppSecurity,
    viewModel: SettingsViewModel,
    handlers: SettingsMainHandlers,
): List<SettingsRowSpec> {
    val lockEnabled = security.appLockEnabled
    return listOf(
        SettingsRowSpec(
            key = "app_lock",
            title = stringResource(R.string.settings_app_lock_title),
            subtitle = stringResource(R.string.settings_app_lock_summary),
            testTag = "settings_app_lock",
            keywords = "app lock pin code password privacy",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Lock,
                title = stringResource(R.string.settings_app_lock_title),
                subtitle =
                    stringResource(
                        if (lockEnabled) {
                            R.string.settings_app_lock_status_on
                        } else {
                            R.string.settings_app_lock_status_off
                        },
                    ),
                onClick = handlers.onAppLockClick,
                testTag = "settings_app_lock",
            )
        },
        SettingsRowSpec(
            key = "change_pin",
            title = stringResource(R.string.app_lock_change_pin),
            testTag = "settings_change_pin",
            keywords = "change pin app lock",
            visible = lockEnabled,
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Key,
                title = stringResource(R.string.app_lock_change_pin),
                onClick = handlers.onChangePinClick,
                testTag = "settings_change_pin",
            )
        },
        SettingsRowSpec(
            key = "lock_timeout",
            title = stringResource(R.string.settings_lock_timeout_title),
            testTag = "settings_lock_timeout",
            keywords = "auto lock timeout app lock",
            visible = lockEnabled,
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.Timer,
                title = stringResource(R.string.settings_lock_timeout_title),
                value = lockTimeoutLabel(security.lockTimeoutSeconds),
                onClick = { handlers.onOpenSheet(SettingsSheet.LOCK_TIMEOUT) },
                testTag = "settings_lock_timeout",
            )
        },
        SettingsRowSpec(
            key = "biometrics",
            title = stringResource(R.string.settings_app_lock_biometrics),
            subtitle = stringResource(R.string.settings_app_lock_biometrics_summary),
            testTag = "app_lock_biometrics_switch",
            keywords = "biometrics fingerprint face unlock app lock",
            visible = lockEnabled && biometricsAvailable(context),
        ) {
            SettingsSwitch(
                icon = Icons.Filled.Fingerprint,
                label = stringResource(R.string.settings_app_lock_biometrics),
                description = stringResource(R.string.settings_app_lock_biometrics_summary),
                checked = security.appLockBiometrics,
                onCheckedChange = viewModel::setAppLockBiometrics,
                testTag = "app_lock_biometrics_switch",
            )
        },
        SettingsRowSpec(
            key = "secure_window",
            title = stringResource(R.string.settings_secure_window_title),
            subtitle = stringResource(R.string.settings_secure_window_summary),
            testTag = "secure_window_switch",
            keywords = "hide content app switcher recent apps screenshots privacy secure window",
        ) {
            SettingsSwitch(
                icon = Icons.Filled.VisibilityOff,
                label = stringResource(R.string.settings_secure_window_title),
                description = stringResource(R.string.settings_secure_window_summary),
                checked = security.secureWindow,
                onCheckedChange = viewModel::setSecureWindow,
                testTag = "secure_window_switch",
            )
        },
        SettingsRowSpec(
            key = "hide_previews",
            title = stringResource(R.string.settings_hide_previews_title),
            subtitle = stringResource(R.string.settings_hide_previews_summary),
            testTag = "hide_previews_switch",
            keywords = "hide notification previews lock screen privacy sensitive",
        ) {
            SettingsSwitch(
                icon = Icons.Filled.NotificationsOff,
                label = stringResource(R.string.settings_hide_previews_title),
                description = stringResource(R.string.settings_hide_previews_summary),
                checked = security.hideNotificationPreviews,
                onCheckedChange = viewModel::setHideNotificationPreviews,
                testTag = "hide_previews_switch",
            )
        },
    )
}

@Composable
private fun storageRows(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    actions: SettingsNavActions,
    handlers: SettingsMainHandlers,
): List<SettingsRowSpec> =
    listOf(
        SettingsRowSpec(
            key = "storage_usage",
            title = stringResource(R.string.storage_title),
            subtitle = stringResource(R.string.settings_storage_summary),
            testTag = "settings_storage",
            keywords = "storage usage space attachments messages",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Storage,
                title = stringResource(R.string.storage_title),
                subtitle = stringResource(R.string.settings_storage_summary),
                onClick = actions.onStorageClicked,
                testTag = "settings_storage",
            )
        },
        SettingsRowSpec(
            key = "retention",
            title = stringResource(R.string.settings_retention_title),
            testTag = "settings_retention",
            keywords = "keep messages retention delete days forever history",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.AutoDelete,
                title = stringResource(R.string.settings_retention_title),
                value =
                    if (settings.retentionDays <= 0) {
                        stringResource(R.string.settings_retention_off)
                    } else {
                        stringResource(R.string.settings_retention_days, settings.retentionDays)
                    },
                onClick = { handlers.onOpenSheet(SettingsSheet.RETENTION) },
                testTag = "settings_retention",
            )
        },
        SettingsRowSpec(
            key = "mms_quality",
            title = stringResource(R.string.settings_mms_quality_title),
            testTag = "settings_mms_quality",
            keywords = "mms photo quality image economy standard high",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.Image,
                title = stringResource(R.string.settings_mms_quality_title),
                value = stringResource(settings.mmsQuality.labelRes()),
                onClick = { handlers.onOpenSheet(SettingsSheet.MMS_QUALITY) },
                testTag = "settings_mms_quality",
            )
        },
        SettingsRowSpec(
            key = "auto_compress",
            title = stringResource(R.string.settings_auto_compress_title),
            subtitle = stringResource(R.string.settings_auto_compress_summary),
            testTag = "settings_auto_compress_photos",
            keywords = "compress old mms photos jpeg storage",
        ) {
            SettingsSwitch(
                icon = Icons.Filled.Image,
                label = stringResource(R.string.settings_auto_compress_title),
                description = stringResource(R.string.settings_auto_compress_summary),
                checked = settings.autoCompressOldMmsPhotos,
                onCheckedChange = viewModel::setAutoCompressOldMmsPhotos,
                testTag = "settings_auto_compress_photos",
            )
        },
        SettingsRowSpec(
            key = "auto_delete_otp",
            title = stringResource(R.string.settings_auto_delete_otp_title),
            subtitle = stringResource(R.string.settings_auto_delete_otp_summary),
            testTag = "settings_auto_delete_otp",
            keywords = "delete codes otp verification 24 hours",
        ) {
            SettingsSwitch(
                icon = Icons.Filled.Password,
                label = stringResource(R.string.settings_auto_delete_otp_title),
                description = stringResource(R.string.settings_auto_delete_otp_summary),
                checked = settings.autoDeleteOtp,
                onCheckedChange = viewModel::setAutoDeleteOtp,
                testTag = "settings_auto_delete_otp",
            )
        },
        SettingsRowSpec(
            key = "auto_backup",
            title = stringResource(R.string.settings_auto_backup_title),
            testTag = "settings_auto_backup",
            keywords = "automatic backup folder password back up now schedule daily weekly monthly json",
        ) {
            SettingsChoiceRow(
                icon = Icons.Filled.Backup,
                title = stringResource(R.string.settings_auto_backup_title),
                value = autoBackupLabel(settings.autoBackupIntervalDays),
                onClick = { handlers.onOpenSubScreen(SettingsSubScreen.AUTO_BACKUP) },
                testTag = "settings_auto_backup",
            )
        },
        SettingsRowSpec(
            key = "import",
            title = stringResource(R.string.settings_import_title),
            subtitle = stringResource(R.string.settings_import_summary),
            testTag = "settings_import",
            keywords = "import restore conversations backup json xml sms backup restore",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.FileUpload,
                title = stringResource(R.string.settings_import_title),
                subtitle = stringResource(R.string.settings_import_summary),
                onClick = handlers.onImportClick,
                testTag = "settings_import",
            )
        },
        SettingsRowSpec(
            key = "export",
            title = stringResource(R.string.settings_export_title),
            subtitle = stringResource(R.string.settings_export_summary),
            testTag = "settings_export",
            keywords = "export chats backup json xml txt html file",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.FileDownload,
                title = stringResource(R.string.settings_export_title),
                subtitle = stringResource(R.string.settings_export_summary),
                onClick = actions.onExportClicked,
                testTag = "settings_export",
            )
        },
    )

@Composable
private fun simRows(
    settings: AppSettings,
    sims: List<SimInfo>,
    viewModel: SettingsViewModel,
    handlers: SettingsMainHandlers,
): List<SettingsRowSpec> =
    buildList {
        add(
            SettingsRowSpec(
                key = "default_sim",
                title = stringResource(R.string.chat_sim_choose_title),
                testTag = "settings_default_sim",
                keywords = "default sim card send from new messages",
            ) {
                SettingsChoiceRow(
                    icon = Icons.Filled.SimCard,
                    title = stringResource(R.string.chat_sim_choose_title),
                    value = defaultSimLabel(sims, settings.defaultSimId),
                    onClick = { handlers.onOpenSheet(SettingsSheet.DEFAULT_SIM) },
                    testTag = "settings_default_sim",
                )
            },
        )
        sims.forEachIndexed { index, sim ->
            val label = simLabel(sim, index)
            val headingTag = "settings_sim_heading_${sim.subscriptionId}"
            add(
                SettingsRowSpec(
                    key = headingTag,
                    title = label,
                    testTag = headingTag,
                    searchable = false,
                ) {
                    SettingsSubheading(title = label, modifier = Modifier.testTag(headingTag))
                },
            )
            add(
                SettingsRowSpec(
                    key = "sim_sound_${sim.subscriptionId}",
                    title = stringResource(R.string.settings_sim_sound_title, label),
                    testTag = "settings_sim_sound_${sim.subscriptionId}",
                    keywords = "sim sound notification ringtone tone",
                ) {
                    SettingsChoiceRow(
                        icon = Icons.Filled.Notifications,
                        title = stringResource(R.string.settings_sim_sound_title, label),
                        value = simSoundLabel(settings.simSoundUris[sim.subscriptionId]),
                        onClick = { handlers.onPickSimSound(sim) },
                        testTag = "settings_sim_sound_${sim.subscriptionId}",
                    )
                },
            )
            add(
                SettingsRowSpec(
                    key = "sim_vibration_${sim.subscriptionId}",
                    title = stringResource(R.string.settings_sim_vibration_title, label),
                    testTag = "settings_sim_vibration_${sim.subscriptionId}",
                    keywords = "sim vibration vibrate notification",
                ) {
                    SettingsSwitch(
                        icon = Icons.Filled.Vibration,
                        label = stringResource(R.string.settings_sim_vibration_title, label),
                        checked = sim.subscriptionId !in settings.simVibrationOff,
                        onCheckedChange = { enabled ->
                            viewModel.setSimVibration(sim.subscriptionId, enabled)
                        },
                        testTag = "settings_sim_vibration_${sim.subscriptionId}",
                    )
                },
            )
        }
    }

@Composable
private fun aboutRows(handlers: SettingsMainHandlers): List<SettingsRowSpec> =
    listOf(
        SettingsRowSpec(
            key = "version",
            title = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
            testTag = "app_version",
            searchable = false,
        ) {
            SettingsInfo(
                label = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                testTag = "app_version",
            )
        },
        SettingsRowSpec(
            key = "licenses",
            title = stringResource(R.string.settings_licenses_title),
            subtitle = stringResource(R.string.settings_licenses_summary),
            testTag = "settings_licenses",
            keywords = "licenses open source apache notice copyright",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Article,
                title = stringResource(R.string.settings_licenses_title),
                subtitle = stringResource(R.string.settings_licenses_summary),
                onClick = { handlers.onOpenSubScreen(SettingsSubScreen.LICENSES) },
                testTag = "settings_licenses",
            )
        },
        SettingsRowSpec(
            key = "privacy_note",
            title = stringResource(R.string.settings_about_privacy),
            testTag = "app_privacy_note",
            searchable = false,
        ) {
            SettingsNote(
                text = stringResource(R.string.settings_about_privacy),
                modifier = Modifier.testTag("app_privacy_note"),
            )
        },
    )
