package com.m4isper.messagesapp.presentation.settings

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Archive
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
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Quickreply
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.BuildConfig
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.backup.isEncryptedBackup
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.AutoBackup
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.LockTimeout
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.Retention
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.model.UnreadReminder
import com.m4isper.messagesapp.domain.sim.resolveSimChoice
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.backup.AutoBackupAlarmScheduler
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.retention.RetentionReceiver
import com.m4isper.messagesapp.presentation.security.AppLockDialog
import com.m4isper.messagesapp.presentation.security.ChangePinDialog
import com.m4isper.messagesapp.presentation.security.biometricsAvailable
import com.m4isper.messagesapp.presentation.settings.components.SettingsActionRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoice
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoiceRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoiceSheet
import com.m4isper.messagesapp.presentation.settings.components.SettingsInfo
import com.m4isper.messagesapp.presentation.settings.components.SettingsSection
import com.m4isper.messagesapp.presentation.settings.components.SettingsSwitch
import com.m4isper.messagesapp.presentation.widget.MessagesWidgetProvider
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.components.SwipeActions
import com.m4isper.messagesapp.ui.components.labelRes
import com.m4isper.messagesapp.ui.components.sides
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsSheet {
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

/**
 * Настройки в стиле «Контактов»: карточки-секции с иконками, строки выбора
 * открывают нижний лист, переключатели применяются сразу. Всё хранится только на устройстве.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("CyclomaticComplexMethod") // Осознанно: экран собирает все секции настроек и листы в одном месте.
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    onLanguageClicked: () -> Unit = {},
    onSwipeActionsClicked: () -> Unit = {},
    onTemplatesClicked: () -> Unit = {},
    onBlockedWordsClicked: () -> Unit = {},
    onScheduledClicked: () -> Unit = {},
    onSpamClicked: () -> Unit = {},
    onArchiveRulesClicked: () -> Unit = {},
    onForwardRulesClicked: () -> Unit = {},
    onChatFoldersClicked: () -> Unit = {},
    onExportClicked: () -> Unit = {},
    onStorageClicked: () -> Unit = {},
    viewModel: SettingsViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val simSoundPickerTitle = stringResource(R.string.chat_sound_pick)
    var showAppLockDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var pendingEncryptedImport by remember { mutableStateOf<String?>(null) }
    var importPasswordWrong by remember { mutableStateOf(false) }
    var showBackupPasswordDialog by remember { mutableStateOf(false) }
    var quietHoursTarget by remember { mutableStateOf<QuietHoursTarget?>(null) }
    var autoReplyTimeTarget by remember { mutableStateOf<QuietHoursTarget?>(null) }
    var showAutoReplyTextDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var pendingSimSoundId by remember { mutableStateOf<Int?>(null) }
    val simSoundPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val simId = pendingSimSoundId
            pendingSimSoundId = null
            if (result.resultCode == Activity.RESULT_OK && simId != null) {
                val picked =
                    result.data?.let { data ->
                        IntentCompat.getParcelableExtra(
                            data,
                            RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                            Uri::class.java,
                        )
                    }
                val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                viewModel.setSimSound(simId, picked?.takeIf { uri -> uri != defaultUri }?.toString())
            }
        }
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val text =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver
                                    .openInputStream(uri)
                                    ?.bufferedReader(Charsets.UTF_8)
                                    ?.use { it.readText() }
                            }.getOrNull()
                        }
                    if (text == null) {
                        Toast.makeText(context, R.string.import_read_failed, Toast.LENGTH_SHORT).show()
                    } else if (isEncryptedBackup(text)) {
                        importPasswordWrong = false
                        pendingEncryptedImport = text
                    } else {
                        pendingImport = text
                    }
                }
            }
        }
    val folderPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                // Доступ к папке переживает перезапуск: без него фоновый будильник не запишет копию.
                ignoreFailure {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                }
                viewModel.setAutoBackupFolder(uri.toString())
            }
        }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val importResult by viewModel.importResult.collectAsStateWithLifecycle()
    val settings = uiState.settings
    // Зашифрованный файл: неверный пароль оставляет диалог открытым с подсказкой,
    // успешный импорт закрывает его и показывает итог.
    LaunchedEffect(importResult) {
        val result = importResult ?: return@LaunchedEffect
        if (pendingEncryptedImport != null) {
            if (result.wrongPassword) {
                importPasswordWrong = true
                viewModel.clearImportResult()
            } else if (!result.passwordRequired) {
                pendingEncryptedImport = null
            }
        }
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipeSides =
        remember(settings.swipeStartAction, settings.swipeEndAction, rtl) {
            SwipeActions(start = settings.swipeStartAction, end = settings.swipeEndAction).sides(rtl)
        }
    var openSheet by remember { mutableStateOf<SettingsSheet?>(null) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.settings_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "settings_back_button",
            )
        },
    ) { innerPadding ->
        // Читаемая колонка: на планшете список настроек центрирован, а не растянут на всю ширину.
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = spacing.s),
            ) {
                SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                    SettingsChoiceRow(
                        icon = Icons.Filled.Palette,
                        title = stringResource(R.string.settings_theme_title),
                        value = stringResource(settings.themeMode.labelRes()),
                        onClick = { openSheet = SettingsSheet.THEME },
                        testTag = "settings_theme",
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingsSwitch(
                            icon = Icons.Filled.ColorLens,
                            label = stringResource(R.string.settings_dynamic_color_title),
                            description = stringResource(R.string.settings_dynamic_color_summary),
                            checked = settings.dynamicColor,
                            onCheckedChange = viewModel::setDynamicColor,
                            testTag = "dynamic_color_switch",
                        )
                    }
                    // AMOLED-фон имеет смысл только при тёмной теме: системной или выбранной вручную.
                    if (settings.themeMode.isDark(isSystemInDarkTheme())) {
                        SettingsSwitch(
                            icon = Icons.Filled.DarkMode,
                            label = stringResource(R.string.settings_amoled_title),
                            description = stringResource(R.string.settings_amoled_summary),
                            checked = settings.amoledBlack,
                            onCheckedChange = viewModel::setAmoledBlack,
                            testTag = "amoled_black_switch",
                        )
                    }
                    // Акцент брендовой палитры виден, только когда динамические цвета не перекрывают её.
                    if (!settings.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        SettingsChoiceRow(
                            icon = Icons.Filled.Brush,
                            title = stringResource(R.string.settings_accent_title),
                            value = stringResource(settings.accentColor.labelRes()),
                            onClick = { openSheet = SettingsSheet.ACCENT },
                            testTag = "settings_accent",
                        )
                    }
                    SettingsChoiceRow(
                        icon = Icons.Filled.Language,
                        title = stringResource(R.string.settings_language),
                        value =
                            if (settings.appLanguage.isEmpty()) {
                                stringResource(R.string.settings_language_system)
                            } else {
                                languageNativeName(settings.appLanguage)
                            },
                        onClick = onLanguageClicked,
                        testTag = "settings_language",
                    )
                    SettingsChoiceRow(
                        icon = Icons.Filled.FormatSize,
                        title = stringResource(R.string.settings_chat_text_size_title),
                        value = stringResource(settings.chatTextSize.labelRes()),
                        onClick = { openSheet = SettingsSheet.CHAT_TEXT_SIZE },
                        testTag = "settings_chat_text_size",
                    )
                    SettingsChoiceRow(
                        icon = Icons.Filled.SwapHoriz,
                        title = stringResource(R.string.settings_swipe_actions),
                        value =
                            stringResource(
                                R.string.settings_swipe_summary,
                                stringResource(swipeSides.right.labelRes()),
                                stringResource(swipeSides.left.labelRes()),
                            ),
                        onClick = onSwipeActionsClicked,
                        testTag = "settings_swipe_actions",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Folder,
                        title = stringResource(R.string.settings_chat_folders_title),
                        subtitle = stringResource(R.string.settings_chat_folders_summary),
                        onClick = onChatFoldersClicked,
                        testTag = "settings_chat_folders",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Quickreply,
                        title = stringResource(R.string.settings_templates_title),
                        subtitle = stringResource(R.string.settings_templates_summary),
                        onClick = onTemplatesClicked,
                        testTag = "settings_templates",
                    )
                }
                SettingsSection(title = stringResource(R.string.settings_section_messages)) {
                    SettingsSwitch(
                        icon = Icons.Filled.Edit,
                        label = stringResource(R.string.settings_signature_title),
                        description = stringResource(R.string.settings_signature_summary),
                        checked = settings.signatureEnabled,
                        onCheckedChange = viewModel::setSignatureEnabled,
                        testTag = "settings_signature",
                    )
                    if (settings.signatureEnabled) {
                        SettingsActionRow(
                            icon = Icons.Filled.Edit,
                            title = stringResource(R.string.settings_signature_text_title),
                            subtitle =
                                settings.signatureText.ifBlank {
                                    stringResource(R.string.settings_signature_text_empty)
                                },
                            onClick = { showSignatureDialog = true },
                            testTag = "settings_signature_text",
                        )
                    }
                }
                SettingsSection(title = stringResource(R.string.settings_section_notifications)) {
                    SettingsSwitch(
                        icon = Icons.Filled.Notifications,
                        label = stringResource(R.string.settings_notifications_title),
                        description = stringResource(R.string.settings_notifications_summary),
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setNotificationsEnabled(enabled)
                            // Выключили — убираем уже показанные уведомления из шторки.
                            if (!enabled) IncomingSmsNotifier.cancelAll(context)
                        },
                        testTag = "notifications_switch",
                    )
                    SettingsSwitch(
                        icon = Icons.Filled.NotificationsOff,
                        label = stringResource(R.string.settings_quiet_hours_title),
                        description = stringResource(R.string.settings_quiet_hours_summary),
                        checked = settings.quietHoursEnabled,
                        onCheckedChange = viewModel::setQuietHoursEnabled,
                        testTag = "settings_quiet_hours",
                    )
                    if (settings.quietHoursEnabled) {
                        SettingsChoiceRow(
                            icon = Icons.Filled.Schedule,
                            title = stringResource(R.string.settings_quiet_hours_start_title),
                            value = formatQuietTime(settings.quietHoursStartMinutes),
                            onClick = { quietHoursTarget = QuietHoursTarget.START },
                            testTag = "settings_quiet_hours_start",
                        )
                        SettingsChoiceRow(
                            icon = Icons.Filled.Schedule,
                            title = stringResource(R.string.settings_quiet_hours_end_title),
                            value = formatQuietTime(settings.quietHoursEndMinutes),
                            onClick = { quietHoursTarget = QuietHoursTarget.END },
                            testTag = "settings_quiet_hours_end",
                        )
                        SettingsSwitch(
                            icon = Icons.Filled.PushPin,
                            label = stringResource(R.string.settings_quiet_hours_skip_important_title),
                            description = stringResource(R.string.settings_quiet_hours_skip_important_summary),
                            checked = settings.quietHoursSkipImportant,
                            onCheckedChange = viewModel::setQuietHoursSkipImportant,
                            testTag = "settings_quiet_hours_skip_important",
                        )
                        SettingsSwitch(
                            icon = Icons.Filled.Schedule,
                            label = stringResource(R.string.settings_quiet_hours_weekend_title),
                            description = stringResource(R.string.settings_quiet_hours_weekend_summary),
                            checked = settings.quietHoursWeekendEnabled,
                            onCheckedChange = viewModel::setQuietHoursWeekendEnabled,
                            testTag = "settings_quiet_hours_weekend",
                        )
                        if (settings.quietHoursWeekendEnabled) {
                            SettingsChoiceRow(
                                icon = Icons.Filled.Schedule,
                                title = stringResource(R.string.settings_quiet_hours_weekend_start_title),
                                value = formatQuietTime(settings.quietHoursWeekendStartMinutes),
                                onClick = { quietHoursTarget = QuietHoursTarget.WEEKEND_START },
                                testTag = "settings_quiet_hours_weekend_start",
                            )
                            SettingsChoiceRow(
                                icon = Icons.Filled.Schedule,
                                title = stringResource(R.string.settings_quiet_hours_weekend_end_title),
                                value = formatQuietTime(settings.quietHoursWeekendEndMinutes),
                                onClick = { quietHoursTarget = QuietHoursTarget.WEEKEND_END },
                                testTag = "settings_quiet_hours_weekend_end",
                            )
                        }
                    }
                    SettingsSwitch(
                        icon = Icons.Filled.Quickreply,
                        label = stringResource(R.string.settings_auto_reply_title),
                        description = stringResource(R.string.settings_auto_reply_summary),
                        checked = settings.autoReplyEnabled,
                        onCheckedChange = viewModel::setAutoReplyEnabled,
                        testTag = "settings_auto_reply",
                    )
                    SettingsSwitch(
                        icon = Icons.Filled.Refresh,
                        label = stringResource(R.string.settings_auto_retry_title),
                        description = stringResource(R.string.settings_auto_retry_summary),
                        checked = settings.autoRetryFailed,
                        onCheckedChange = viewModel::setAutoRetryFailed,
                        testTag = "settings_auto_retry",
                    )
                    if (settings.autoReplyEnabled) {
                        SettingsActionRow(
                            icon = Icons.Filled.Quickreply,
                            title = stringResource(R.string.settings_auto_reply_text_title),
                            subtitle =
                                settings.autoReplyText.ifBlank {
                                    stringResource(R.string.settings_auto_reply_text_empty)
                                },
                            onClick = { showAutoReplyTextDialog = true },
                            testTag = "settings_auto_reply_text",
                        )
                        SettingsSwitch(
                            icon = Icons.Filled.Person,
                            label = stringResource(R.string.settings_auto_reply_contacts_only_title),
                            description = stringResource(R.string.settings_auto_reply_contacts_only_summary),
                            checked = settings.autoReplyContactsOnly,
                            onCheckedChange = viewModel::setAutoReplyContactsOnly,
                            testTag = "settings_auto_reply_contacts_only",
                        )
                        val allDay = settings.autoReplyStartMinutes == settings.autoReplyEndMinutes
                        SettingsChoiceRow(
                            icon = Icons.Filled.Schedule,
                            title = stringResource(R.string.settings_auto_reply_start_title),
                            value =
                                if (allDay) {
                                    stringResource(R.string.settings_auto_reply_all_day)
                                } else {
                                    formatQuietTime(settings.autoReplyStartMinutes)
                                },
                            onClick = { autoReplyTimeTarget = QuietHoursTarget.START },
                            testTag = "settings_auto_reply_start",
                        )
                        SettingsChoiceRow(
                            icon = Icons.Filled.Schedule,
                            title = stringResource(R.string.settings_auto_reply_end_title),
                            value =
                                if (allDay) {
                                    stringResource(R.string.settings_auto_reply_all_day)
                                } else {
                                    formatQuietTime(settings.autoReplyEndMinutes)
                                },
                            onClick = { autoReplyTimeTarget = QuietHoursTarget.END },
                            testTag = "settings_auto_reply_end",
                        )
                    }
                    SettingsChoiceRow(
                        icon = Icons.Filled.Schedule,
                        title = stringResource(R.string.settings_reminder_title),
                        value = reminderLabel(settings.unreadReminderMinutes),
                        onClick = { openSheet = SettingsSheet.REMINDER },
                        testTag = "settings_reminder",
                    )
                    SettingsActionRow(
                        icon = Icons.AutoMirrored.Filled.ScheduleSend,
                        title = stringResource(R.string.settings_scheduled_title),
                        subtitle = stringResource(R.string.settings_scheduled_summary),
                        onClick = onScheduledClicked,
                        testTag = "settings_scheduled",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Tune,
                        title = stringResource(R.string.settings_notification_channel),
                        subtitle = stringResource(R.string.settings_notification_channel_summary),
                        onClick = { openNotificationSettings(context) },
                        testTag = "settings_notification_channel",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.ChatBubble,
                        title = stringResource(R.string.settings_bubbles_title),
                        subtitle = stringResource(R.string.settings_bubbles_summary),
                        onClick = { openBubbleSettings(context) },
                        testTag = "settings_bubbles",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Block,
                        title = stringResource(R.string.settings_blocked_words),
                        subtitle = stringResource(R.string.settings_blocked_words_summary),
                        onClick = onBlockedWordsClicked,
                        testTag = "settings_blocked_words",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Report,
                        title = stringResource(R.string.settings_spam_title),
                        subtitle = stringResource(R.string.settings_spam_summary),
                        onClick = onSpamClicked,
                        testTag = "settings_spam",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Archive,
                        title = stringResource(R.string.settings_archive_rules_title),
                        subtitle = stringResource(R.string.settings_archive_rules_summary),
                        onClick = onArchiveRulesClicked,
                        testTag = "settings_archive_rules",
                    )
                    SettingsActionRow(
                        icon = Icons.AutoMirrored.Filled.Forward,
                        title = stringResource(R.string.settings_forward_rules_title),
                        subtitle = stringResource(R.string.settings_forward_rules_summary),
                        onClick = onForwardRulesClicked,
                        testTag = "settings_forward_rules",
                    )
                }
                SettingsSection(title = stringResource(R.string.settings_section_storage)) {
                    SettingsChoiceRow(
                        icon = Icons.Filled.AutoDelete,
                        title = stringResource(R.string.settings_retention_title),
                        value =
                            if (settings.retentionDays <= 0) {
                                stringResource(R.string.settings_retention_off)
                            } else {
                                stringResource(R.string.settings_retention_days, settings.retentionDays)
                            },
                        onClick = { openSheet = SettingsSheet.RETENTION },
                        testTag = "settings_retention",
                    )
                    SettingsChoiceRow(
                        icon = Icons.Filled.Image,
                        title = stringResource(R.string.settings_mms_quality_title),
                        value = stringResource(settings.mmsQuality.labelRes()),
                        onClick = { openSheet = SettingsSheet.MMS_QUALITY },
                        testTag = "settings_mms_quality",
                    )
                    SettingsSwitch(
                        icon = Icons.Filled.Image,
                        label = stringResource(R.string.settings_auto_compress_title),
                        description = stringResource(R.string.settings_auto_compress_summary),
                        checked = settings.autoCompressOldMmsPhotos,
                        onCheckedChange = viewModel::setAutoCompressOldMmsPhotos,
                        testTag = "settings_auto_compress_photos",
                    )
                    SettingsSwitch(
                        icon = Icons.Filled.Password,
                        label = stringResource(R.string.settings_auto_delete_otp_title),
                        description = stringResource(R.string.settings_auto_delete_otp_summary),
                        checked = settings.autoDeleteOtp,
                        onCheckedChange = viewModel::setAutoDeleteOtp,
                        testTag = "settings_auto_delete_otp",
                    )
                    SettingsChoiceRow(
                        icon = Icons.Filled.Backup,
                        title = stringResource(R.string.settings_auto_backup_title),
                        value = autoBackupLabel(settings.autoBackupIntervalDays),
                        onClick = { openSheet = SettingsSheet.AUTO_BACKUP },
                        testTag = "settings_auto_backup",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Folder,
                        title = stringResource(R.string.settings_auto_backup_folder_title),
                        subtitle = autoBackupFolderLabel(settings.autoBackupFolderUri),
                        onClick = { folderPicker.launch(null) },
                        testTag = "settings_auto_backup_folder",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Password,
                        title = stringResource(R.string.settings_auto_backup_password_title),
                        subtitle =
                            if (settings.autoBackupPassword.isEmpty()) {
                                stringResource(R.string.settings_auto_backup_password_off)
                            } else {
                                stringResource(R.string.settings_auto_backup_password_on)
                            },
                        onClick = { showBackupPasswordDialog = true },
                        testTag = "settings_auto_backup_password",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Storage,
                        title = stringResource(R.string.storage_title),
                        subtitle = stringResource(R.string.settings_storage_summary),
                        onClick = onStorageClicked,
                        testTag = "settings_storage",
                    )
                    if (settings.autoBackupFolderUri.isNotBlank()) {
                        SettingsActionRow(
                            icon = Icons.Filled.Save,
                            title = stringResource(R.string.settings_auto_backup_now_title),
                            subtitle = stringResource(R.string.settings_auto_backup_now_summary),
                            onClick = {
                                scope.launch { showAutoBackupResult(context, viewModel.runAutoBackupNow()) }
                            },
                            testTag = "settings_auto_backup_now",
                        )
                    }
                }
                if (uiState.sims.size > 1) {
                    SettingsSection(title = stringResource(R.string.settings_section_default_sim)) {
                        SettingsChoiceRow(
                            icon = Icons.Filled.SimCard,
                            title = stringResource(R.string.chat_sim_choose_title),
                            value = defaultSimLabel(uiState.sims, settings.defaultSimId),
                            onClick = { openSheet = SettingsSheet.DEFAULT_SIM },
                            testTag = "settings_default_sim",
                        )
                    }
                    SettingsSection(title = stringResource(R.string.settings_section_sim_notifications)) {
                        uiState.sims.forEachIndexed { index, sim ->
                            val label = simLabel(sim, index)
                            SettingsChoiceRow(
                                icon = Icons.Filled.Notifications,
                                title = stringResource(R.string.settings_sim_sound_title, label),
                                value = simSoundLabel(settings.simSoundUris[sim.subscriptionId]),
                                onClick = {
                                    pendingSimSoundId = sim.subscriptionId
                                    val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                                    val current = settings.simSoundUris[sim.subscriptionId]?.toUri() ?: defaultUri
                                    val intent =
                                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(
                                                RingtoneManager.EXTRA_RINGTONE_TYPE,
                                                RingtoneManager.TYPE_NOTIFICATION,
                                            )
                                            putExtra(
                                                RingtoneManager.EXTRA_RINGTONE_TITLE,
                                                simSoundPickerTitle,
                                            )
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, current)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, defaultUri)
                                        }
                                    ignoreFailure { simSoundPicker.launch(intent) }
                                },
                                testTag = "settings_sim_sound_${sim.subscriptionId}",
                            )
                            SettingsSwitch(
                                icon = Icons.Filled.Vibration,
                                label = stringResource(R.string.settings_sim_vibration_title, label),
                                checked = sim.subscriptionId !in settings.simVibrationOff,
                                onCheckedChange = { enabled ->
                                    viewModel.setSimVibration(sim.subscriptionId, enabled)
                                },
                                testTag = "settings_sim_vibration_${sim.subscriptionId}",
                            )
                        }
                    }
                }
                SettingsSection(title = stringResource(R.string.settings_section_security)) {
                    SettingsActionRow(
                        icon = Icons.Filled.Lock,
                        title = stringResource(R.string.settings_app_lock_title),
                        subtitle = stringResource(R.string.settings_app_lock_summary),
                        onClick = { showAppLockDialog = true },
                        testTag = "settings_app_lock",
                    )
                    if (uiState.security.appLockEnabled) {
                        SettingsActionRow(
                            icon = Icons.Filled.Key,
                            title = stringResource(R.string.app_lock_change_pin),
                            onClick = { showChangePinDialog = true },
                            testTag = "settings_change_pin",
                        )
                        SettingsChoiceRow(
                            icon = Icons.Filled.Timer,
                            title = stringResource(R.string.settings_lock_timeout_title),
                            value = lockTimeoutLabel(uiState.security.lockTimeoutSeconds),
                            onClick = { openSheet = SettingsSheet.LOCK_TIMEOUT },
                            testTag = "settings_lock_timeout",
                        )
                        if (biometricsAvailable(context)) {
                            SettingsSwitch(
                                icon = Icons.Filled.Fingerprint,
                                label = stringResource(R.string.settings_app_lock_biometrics),
                                description = stringResource(R.string.settings_app_lock_biometrics_summary),
                                checked = uiState.security.appLockBiometrics,
                                onCheckedChange = viewModel::setAppLockBiometrics,
                                testTag = "app_lock_biometrics_switch",
                            )
                        }
                    }
                    SettingsSwitch(
                        icon = Icons.Filled.VisibilityOff,
                        label = stringResource(R.string.settings_secure_window_title),
                        description = stringResource(R.string.settings_secure_window_summary),
                        checked = uiState.security.secureWindow,
                        onCheckedChange = viewModel::setSecureWindow,
                        testTag = "secure_window_switch",
                    )
                    SettingsSwitch(
                        icon = Icons.Filled.NotificationsOff,
                        label = stringResource(R.string.settings_hide_previews_title),
                        description = stringResource(R.string.settings_hide_previews_summary),
                        checked = uiState.security.hideNotificationPreviews,
                        onCheckedChange = viewModel::setHideNotificationPreviews,
                        testTag = "hide_previews_switch",
                    )
                }
                if (AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported) {
                    SettingsSection(title = stringResource(R.string.settings_section_widgets)) {
                        SettingsActionRow(
                            icon = Icons.Filled.Widgets,
                            title = stringResource(R.string.settings_add_widget_title),
                            subtitle = stringResource(R.string.settings_add_widget_summary),
                            onClick = { requestPinnedWidget(context) },
                            testTag = "settings_add_widget",
                        )
                    }
                }
                SettingsSection(title = stringResource(R.string.settings_section_about)) {
                    SettingsActionRow(
                        icon = Icons.Filled.FileUpload,
                        title = stringResource(R.string.settings_import_title),
                        subtitle = stringResource(R.string.settings_import_summary),
                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                        testTag = "settings_import",
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.FileDownload,
                        title = stringResource(R.string.settings_export_title),
                        subtitle = stringResource(R.string.settings_export_summary),
                        onClick = onExportClicked,
                        testTag = "settings_export",
                    )
                    SettingsInfo(
                        label = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                        testTag = "app_version",
                    )
                    Text(
                        text = stringResource(R.string.settings_about_privacy),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier =
                            Modifier
                                .padding(horizontal = spacing.m, vertical = spacing.xs)
                                .testTag("app_privacy_note"),
                    )
                }
            }
        }
    }

    SettingsSheetHost(
        sheet = openSheet,
        settings = settings,
        security = uiState.security,
        sims = uiState.sims,
        onDismiss = { openSheet = null },
        viewModel = viewModel,
    )
    if (showAppLockDialog) {
        AppLockDialog(
            enabled = uiState.security.appLockEnabled,
            pinHash = uiState.security.pinHash,
            onEnable = viewModel::enableAppLock,
            onDisable = viewModel::disableAppLock,
            onDismiss = { showAppLockDialog = false },
        )
    }
    if (showChangePinDialog) {
        ChangePinDialog(
            pinHash = uiState.security.pinHash,
            onChange = viewModel::changeAppLockPin,
            onDismiss = { showChangePinDialog = false },
        )
    }
    pendingImport?.let { content ->
        ConfirmDialog(
            title = stringResource(R.string.import_confirm_title),
            text = stringResource(R.string.import_confirm_text),
            confirmLabel = stringResource(R.string.import_confirm_action),
            onConfirm = {
                pendingImport = null
                viewModel.importBackup(content)
            },
            onDismiss = { pendingImport = null },
            confirmTestTag = "import_confirm",
            dismissTestTag = "import_cancel",
        )
    }
    importResult?.let { result ->
        if (!result.wrongPassword && !result.passwordRequired) {
            ImportResultDialog(result = result, onDismiss = viewModel::clearImportResult)
        }
    }
    pendingEncryptedImport?.let { content ->
        ImportPasswordDialog(
            wrongPassword = importPasswordWrong,
            onUnlock = { password -> viewModel.importBackup(content, password) },
            onDismiss = {
                pendingEncryptedImport = null
                importPasswordWrong = false
            },
        )
    }
    quietHoursTarget?.let { target ->
        QuietHoursTimeDialog(
            title = stringResource(quietHoursPickTitle(target)),
            initialMinutes = quietHoursInitialMinutes(settings, target),
            confirmTestTag =
                when (target) {
                    QuietHoursTarget.START -> "quiet_hours_start_confirm"
                    QuietHoursTarget.END -> "quiet_hours_end_confirm"
                    QuietHoursTarget.WEEKEND_START -> "quiet_hours_weekend_start_confirm"
                    QuietHoursTarget.WEEKEND_END -> "quiet_hours_weekend_end_confirm"
                },
            onPicked = { minutes ->
                quietHoursTarget = null
                when (target) {
                    QuietHoursTarget.START -> viewModel.setQuietHoursStart(minutes)
                    QuietHoursTarget.END -> viewModel.setQuietHoursEnd(minutes)
                    QuietHoursTarget.WEEKEND_START -> viewModel.setQuietHoursWeekendStart(minutes)
                    QuietHoursTarget.WEEKEND_END -> viewModel.setQuietHoursWeekendEnd(minutes)
                }
            },
            onDismiss = { quietHoursTarget = null },
        )
    }
    autoReplyTimeTarget?.let { target ->
        val isStart = target == QuietHoursTarget.START
        QuietHoursTimeDialog(
            title =
                stringResource(
                    if (isStart) {
                        R.string.settings_auto_reply_start_pick
                    } else {
                        R.string.settings_auto_reply_end_pick
                    },
                ),
            initialMinutes = if (isStart) settings.autoReplyStartMinutes else settings.autoReplyEndMinutes,
            confirmTestTag = if (isStart) "auto_reply_start_confirm" else "auto_reply_end_confirm",
            onPicked = { minutes ->
                autoReplyTimeTarget = null
                if (isStart) viewModel.setAutoReplyStart(minutes) else viewModel.setAutoReplyEnd(minutes)
            },
            onDismiss = { autoReplyTimeTarget = null },
        )
    }
    if (showAutoReplyTextDialog) {
        TextSettingDialog(
            initial = settings.autoReplyText,
            title = stringResource(R.string.settings_auto_reply_dialog_title),
            hint = stringResource(R.string.settings_auto_reply_dialog_hint),
            clearLabel = stringResource(R.string.settings_auto_reply_clear),
            testTag = "auto_reply_text",
            onSave = { text ->
                showAutoReplyTextDialog = false
                viewModel.setAutoReplyText(text)
            },
            onClear = {
                showAutoReplyTextDialog = false
                viewModel.setAutoReplyText("")
            },
            onDismiss = { showAutoReplyTextDialog = false },
        )
    }
    if (showSignatureDialog) {
        TextSettingDialog(
            initial = settings.signatureText,
            title = stringResource(R.string.settings_signature_dialog_title),
            hint = stringResource(R.string.settings_signature_dialog_hint),
            clearLabel = stringResource(R.string.settings_signature_clear),
            testTag = "signature_text",
            onSave = { text ->
                showSignatureDialog = false
                viewModel.setSignatureText(text)
            },
            onClear = {
                showSignatureDialog = false
                viewModel.setSignatureText("")
            },
            onDismiss = { showSignatureDialog = false },
        )
    }
    if (showBackupPasswordDialog) {
        BackupPasswordDialog(
            hasPassword = settings.autoBackupPassword.isNotEmpty(),
            onSave = { password ->
                showBackupPasswordDialog = false
                viewModel.setAutoBackupPassword(password)
            },
            onClear = {
                showBackupPasswordDialog = false
                viewModel.setAutoBackupPassword("")
            },
            onDismiss = { showBackupPasswordDialog = false },
        )
    }
}

/** Один лист выбора за раз: строка применения закрывает его тем же нажатием. */
@Composable
private fun SettingsSheetHost(
    sheet: SettingsSheet?,
    settings: AppSettings,
    security: AppSecurity,
    sims: List<SimInfo>,
    onDismiss: () -> Unit,
    viewModel: SettingsViewModel,
) {
    val context = LocalContext.current
    when (sheet) {
        null -> Unit
        SettingsSheet.THEME ->
            SettingsChoiceSheet(
                title = stringResource(R.string.settings_theme_title),
                options =
                    ThemeMode.entries.map { mode ->
                        SettingsChoice(mode, stringResource(mode.labelRes()), "theme_${mode.name}")
                    },
                selected = settings.themeMode,
                onSelect = {
                    viewModel.chooseTheme(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        SettingsSheet.ACCENT ->
            SettingsChoiceSheet(
                title = stringResource(R.string.settings_accent_title),
                options =
                    AccentColor.entries.map { accent ->
                        SettingsChoice(accent, stringResource(accent.labelRes()), "accent_${accent.name.lowercase()}")
                    },
                selected = settings.accentColor,
                onSelect = {
                    viewModel.setAccentColor(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        SettingsSheet.DEFAULT_SIM ->
            SettingsChoiceSheet(
                title = stringResource(R.string.settings_section_default_sim),
                options = defaultSimOptions(sims),
                selected = resolveSimChoice(settings.defaultSimId, sims),
                onSelect = {
                    viewModel.chooseDefaultSim(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        SettingsSheet.REMINDER ->
            SettingsChoiceSheet(
                title = stringResource(R.string.settings_reminder_title),
                options =
                    UnreadReminder.OPTIONS.map { minutes ->
                        SettingsChoice(minutes, reminderLabel(minutes), "reminder_$minutes")
                    },
                selected = settings.unreadReminderMinutes,
                onSelect = {
                    viewModel.setUnreadReminderMinutes(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        SettingsSheet.LOCK_TIMEOUT ->
            SettingsChoiceSheet(
                title = stringResource(R.string.settings_lock_timeout_title),
                options =
                    LockTimeout.OPTIONS.map { seconds ->
                        SettingsChoice(seconds, lockTimeoutLabel(seconds), "lock_timeout_$seconds")
                    },
                selected = security.lockTimeoutSeconds,
                onSelect = {
                    viewModel.setLockTimeout(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        SettingsSheet.RETENTION ->
            SettingsChoiceSheet(
                title = stringResource(R.string.settings_retention_title),
                options =
                    Retention.DAY_OPTIONS.map { days ->
                        SettingsChoice(
                            days,
                            if (days <= 0) {
                                stringResource(R.string.settings_retention_off)
                            } else {
                                stringResource(R.string.settings_retention_days, days)
                            },
                            "retention_$days",
                        )
                    },
                selected = settings.retentionDays,
                onSelect = {
                    viewModel.setRetentionDays(it)
                    RetentionReceiver.cleanNow(context)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        SettingsSheet.MMS_QUALITY ->
            SettingsChoiceSheet(
                title = stringResource(R.string.settings_mms_quality_title),
                options =
                    MmsQuality.entries.map { quality ->
                        SettingsChoice(
                            quality,
                            stringResource(quality.labelRes()),
                            "mms_quality_${quality.name}",
                        )
                    },
                selected = settings.mmsQuality,
                onSelect = {
                    viewModel.setMmsQuality(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        SettingsSheet.AUTO_BACKUP ->
            SettingsChoiceSheet(
                title = stringResource(R.string.settings_auto_backup_title),
                options =
                    AutoBackup.INTERVAL_OPTIONS.map { days ->
                        SettingsChoice(days, autoBackupLabel(days), "auto_backup_$days")
                    },
                selected = settings.autoBackupIntervalDays,
                onSelect = {
                    viewModel.setAutoBackupInterval(it)
                    AutoBackupAlarmScheduler.schedule(context, it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        SettingsSheet.CHAT_TEXT_SIZE ->
            SettingsChoiceSheet(
                title = stringResource(R.string.settings_chat_text_size_title),
                options =
                    ChatTextSize.entries.map { size ->
                        SettingsChoice(size, stringResource(size.labelRes()), "chat_text_size_${size.name}")
                    },
                selected = settings.chatTextSize,
                onSelect = {
                    viewModel.setChatTextSize(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
    }
}

@StringRes
private fun MmsQuality.labelRes(): Int =
    when (this) {
        MmsQuality.ECONOMY -> R.string.settings_mms_quality_economy
        MmsQuality.STANDARD -> R.string.settings_mms_quality_standard
        MmsQuality.HIGH -> R.string.settings_mms_quality_high
    }

@StringRes
private fun ChatTextSize.labelRes(): Int =
    when (this) {
        ChatTextSize.SMALL -> R.string.chat_text_size_small
        ChatTextSize.NORMAL -> R.string.chat_text_size_normal
        ChatTextSize.LARGE -> R.string.chat_text_size_large
    }

@Composable
private fun lockTimeoutLabel(seconds: Int): String =
    when (seconds) {
        LockTimeout.AFTER_1_MIN -> stringResource(R.string.lock_timeout_1min)
        LockTimeout.AFTER_5_MIN -> stringResource(R.string.lock_timeout_5min)
        else -> stringResource(R.string.lock_timeout_immediately)
    }

@Composable
private fun reminderLabel(minutes: Int): String =
    if (minutes <= 0) {
        stringResource(R.string.settings_reminder_off)
    } else {
        stringResource(R.string.settings_reminder_every, minutes)
    }

@Composable
private fun defaultSimLabel(
    sims: List<SimInfo>,
    defaultSimId: Int?,
): String {
    val activeId = resolveSimChoice(defaultSimId, sims)
    val index = sims.indexOfFirst { it.subscriptionId == activeId }
    return if (index >= 0) {
        simLabel(sims[index], index)
    } else {
        stringResource(R.string.settings_default_sim_system)
    }
}

@Composable
private fun defaultSimOptions(sims: List<SimInfo>): List<SettingsChoice<Int?>> =
    buildList {
        add(
            SettingsChoice(
                value = null,
                label = stringResource(R.string.settings_default_sim_system),
                testTag = "default_sim_system",
            ),
        )
        sims.forEachIndexed { index, sim ->
            add(
                SettingsChoice(
                    value = sim.subscriptionId,
                    label = simLabel(sim, index),
                    testTag = "default_sim_${sim.subscriptionId}",
                ),
            )
        }
    }

@Composable
private fun simLabel(
    sim: SimInfo,
    index: Int,
): String = sim.label.ifBlank { stringResource(R.string.chat_sim_fallback, index + 1) }

@Composable
private fun simSoundLabel(uri: String?): String {
    if (uri == null) return stringResource(R.string.chat_sound_default)
    val context = LocalContext.current
    val title =
        remember(uri) {
            runCatching { RingtoneManager.getRingtone(context, uri.toUri())?.getTitle(context) }.getOrNull()
        }
    return title ?: stringResource(R.string.chat_sound_custom)
}

/** Системный диалог «добавить виджет на главный экран»: поддерживается не всеми лончерами. */
private fun requestPinnedWidget(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) return
    manager.requestPinAppWidget(ComponentName(context, MessagesWidgetProvider::class.java), null, null)
}
