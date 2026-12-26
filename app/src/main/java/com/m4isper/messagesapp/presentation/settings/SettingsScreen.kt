package com.m4isper.messagesapp.presentation.settings

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.m4isper.messagesapp.presentation.retention.RetentionReceiver
import com.m4isper.messagesapp.presentation.security.PinSetupSheet
import com.m4isper.messagesapp.presentation.security.PinVerifySheet
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoice
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoiceSheet
import com.m4isper.messagesapp.presentation.settings.components.SettingsSearchTopBar
import com.m4isper.messagesapp.presentation.settings.components.SettingsSections
import com.m4isper.messagesapp.presentation.widget.MessagesWidgetProvider
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.BrandIcon
import com.m4isper.messagesapp.ui.theme.BrandIcons
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Лист PIN в настройках: установка нового кода или проверка текущего. */
private enum class PinSheet {
    SETUP_ENABLE,
    VERIFY_DISABLE,
    VERIFY_CHANGE,
    SETUP_CHANGE,
}

/**
 * Настройки в стиле «Контактов»: карточки-секции с иконками, строки выбора
 * открывают нижний лист, переключатели применяются сразу. Всё хранится только на устройстве.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("CyclomaticComplexMethod") // Осознанно: экран собирает лаунчеры, каталог, подэкраны и диалоги в одном месте.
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
    val scope = rememberCoroutineScope()
    val simSoundPickerTitle = stringResource(R.string.chat_sound_pick)
    var pinSheet by rememberSaveable { mutableStateOf<PinSheet?>(null) }
    var verifiedPin by rememberSaveable { mutableStateOf("") }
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
    var openSheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var subScreen by rememberSaveable { mutableStateOf<SettingsSubScreen?>(null) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var supportSheetVisible by rememberSaveable { mutableStateOf(false) }
    val closeSearch = {
        searchActive = false
        searchQuery = ""
    }
    val navActions =
        SettingsNavActions(
            onLanguageClicked = onLanguageClicked,
            onSwipeActionsClicked = onSwipeActionsClicked,
            onTemplatesClicked = onTemplatesClicked,
            onBlockedWordsClicked = onBlockedWordsClicked,
            onScheduledClicked = onScheduledClicked,
            onSpamClicked = onSpamClicked,
            onArchiveRulesClicked = onArchiveRulesClicked,
            onForwardRulesClicked = onForwardRulesClicked,
            onChatFoldersClicked = onChatFoldersClicked,
            onExportClicked = onExportClicked,
            onStorageClicked = onStorageClicked,
        )
    val mainSections =
        buildMainSettingsSections(
            context = context,
            settings = settings,
            security = uiState.security,
            sims = uiState.sims,
            viewModel = viewModel,
            actions = navActions,
            handlers =
                SettingsMainHandlers(
                    onOpenSheet = { openSheet = it },
                    onOpenSubScreen = { subScreen = it },
                    onAppLockClick = {
                        pinSheet =
                            if (uiState.security.appLockEnabled) {
                                PinSheet.VERIFY_DISABLE
                            } else {
                                PinSheet.SETUP_ENABLE
                            }
                    },
                    onChangePinClick = { pinSheet = PinSheet.VERIFY_CHANGE },
                    onSignatureTextClick = { showSignatureDialog = true },
                    onImportClick = { importLauncher.launch(arrayOf("*/*")) },
                    onPickSimSound = { sim ->
                        pendingSimSoundId = sim.subscriptionId
                        val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                        val current = settings.simSoundUris[sim.subscriptionId]?.toUri() ?: defaultUri
                        val intent =
                            Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(
                                    RingtoneManager.EXTRA_RINGTONE_TYPE,
                                    RingtoneManager.TYPE_NOTIFICATION,
                                )
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, simSoundPickerTitle)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, current)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, defaultUri)
                            }
                        ignoreFailure { simSoundPicker.launch(intent) }
                    },
                    onAddWidgetClick = { requestPinnedWidget(context) },
                    onSupportClick = { supportSheetVisible = true },
                ),
        )
    val activeSubScreen = subScreen
    val subScreenHandlers =
        SettingsSubScreenHandlers(
            onQuietHoursTarget = { quietHoursTarget = it },
            onAutoReplyTarget = { autoReplyTimeTarget = it },
            onAutoReplyTextClick = { showAutoReplyTextDialog = true },
            onBackupIntervalClick = { openSheet = SettingsSheet.AUTO_BACKUP },
            onBackupFolderClick = { folderPicker.launch(null) },
            onBackupPasswordClick = { showBackupPasswordDialog = true },
            onBackupNow = { scope.launch { showAutoBackupResult(context, viewModel.runAutoBackupNow()) } },
        )
    BackHandler(enabled = activeSubScreen != null) { subScreen = null }
    BackHandler(enabled = activeSubScreen == null && searchActive) { closeSearch() }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            when {
                activeSubScreen != null -> {
                    ScreenTopBar(
                        title = stringResource(settingsSubScreenTitleRes(activeSubScreen)),
                        showBackButton = true,
                        onBack = { subScreen = null },
                        backTestTag = "settings_sub_back",
                    )
                }
                searchActive -> {
                    SettingsSearchTopBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onClose = closeSearch,
                    )
                }
                else -> {
                    ScreenTopBar(
                        title = stringResource(R.string.settings_title),
                        showBackButton = showBackButton,
                        onBack = onBack,
                        backTestTag = "settings_back_button",
                        actions = {
                            IconButton(
                                onClick = { searchActive = true },
                                modifier = Modifier.testTag("settings_search_action"),
                            ) {
                                BrandIcon(
                                    imageVector = BrandIcons.Search,
                                    contentDescription = stringResource(R.string.settings_search_hint),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        // Читаемая колонка: на планшете список настроек центрирован, а не растянут на всю ширину.
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            if (activeSubScreen != null) {
                SettingsSubScreenContent(
                    subScreen = activeSubScreen,
                    settings = settings,
                    viewModel = viewModel,
                    handlers = subScreenHandlers,
                )
            } else {
                val filteredSections = SettingsSearch.filterSections(mainSections, searchQuery)
                if (searchQuery.isNotBlank() && filteredSections.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.SearchOff,
                        title = stringResource(R.string.settings_search_empty),
                        modifier = Modifier.testTag("settings_search_empty"),
                    )
                } else {
                    SettingsSections(
                        sections = filteredSections,
                        animate = searchQuery.isBlank(),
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
    if (supportSheetVisible) {
        SupportSheet(onDismiss = { supportSheetVisible = false })
    }
    val activePinSheet = pinSheet
    if (activePinSheet != null) {
        when (activePinSheet) {
            PinSheet.SETUP_ENABLE ->
                PinSetupSheet(
                    onConfirm = { pin ->
                        pinSheet = null
                        viewModel.enableAppLock(pin)
                    },
                    onDismiss = { pinSheet = null },
                )
            PinSheet.VERIFY_DISABLE ->
                PinVerifySheet(
                    title = stringResource(R.string.app_lock_disable_hint),
                    pinHash = uiState.security.pinHash,
                    onVerified = {
                        pinSheet = null
                        viewModel.disableAppLock()
                    },
                    onDismiss = { pinSheet = null },
                )
            PinSheet.VERIFY_CHANGE ->
                PinVerifySheet(
                    title = stringResource(R.string.app_lock_current_hint),
                    pinHash = uiState.security.pinHash,
                    onVerified = { current ->
                        verifiedPin = current
                        pinSheet = PinSheet.SETUP_CHANGE
                    },
                    onDismiss = { pinSheet = null },
                )
            PinSheet.SETUP_CHANGE ->
                PinSetupSheet(
                    onConfirm = { pin ->
                        pinSheet = null
                        viewModel.changeAppLockPin(verifiedPin, pin)
                        verifiedPin = ""
                    },
                    onDismiss = {
                        pinSheet = null
                        verifiedPin = ""
                    },
                )
        }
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
internal fun MmsQuality.labelRes(): Int =
    when (this) {
        MmsQuality.ECONOMY -> R.string.settings_mms_quality_economy
        MmsQuality.STANDARD -> R.string.settings_mms_quality_standard
        MmsQuality.HIGH -> R.string.settings_mms_quality_high
    }

@StringRes
internal fun ChatTextSize.labelRes(): Int =
    when (this) {
        ChatTextSize.SMALL -> R.string.chat_text_size_small
        ChatTextSize.NORMAL -> R.string.chat_text_size_normal
        ChatTextSize.LARGE -> R.string.chat_text_size_large
    }

@Composable
internal fun lockTimeoutLabel(seconds: Int): String =
    when (seconds) {
        LockTimeout.AFTER_1_MIN -> stringResource(R.string.lock_timeout_1min)
        LockTimeout.AFTER_5_MIN -> stringResource(R.string.lock_timeout_5min)
        else -> stringResource(R.string.lock_timeout_immediately)
    }

@Composable
internal fun reminderLabel(minutes: Int): String =
    if (minutes <= 0) {
        stringResource(R.string.settings_reminder_off)
    } else {
        stringResource(R.string.settings_reminder_every, minutes)
    }

@Composable
internal fun defaultSimLabel(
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
internal fun simLabel(
    sim: SimInfo,
    index: Int,
): String = sim.label.ifBlank { stringResource(R.string.chat_sim_fallback, index + 1) }

@Composable
internal fun simSoundLabel(uri: String?): String {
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
