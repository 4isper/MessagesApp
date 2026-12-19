package com.m4isper.messagesapp.presentation.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.BuildConfig
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.sim.resolveSimChoice
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.settings.components.SettingsActionRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoice
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoiceRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsChoiceSheet
import com.m4isper.messagesapp.presentation.settings.components.SettingsInfo
import com.m4isper.messagesapp.presentation.settings.components.SettingsSection
import com.m4isper.messagesapp.presentation.settings.components.SettingsSwitch
import com.m4isper.messagesapp.presentation.widget.MessagesWidgetProvider
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Листы выбора, которые открывает свёрнутая строка настроек. */
private enum class SettingsSheet {
    THEME,
    DEFAULT_SIM,
}

/**
 * Настройки в стиле «Контактов»: карточки-секции с иконками, строки выбора
 * открывают нижний лист, переключатели применяются сразу. Всё хранится только на устройстве.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    onLanguageClicked: () -> Unit = {},
    viewModel: SettingsViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.settings
    var openSheet by remember { mutableStateOf<SettingsSheet?>(null) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            BoxWithConstraints {
                // Без стрелки заголовок встаёт по колонке контента: иначе на широком
                // окне он липнет к краю, а карточки стоят по центру.
                val titleInset =
                    if (showBackButton) {
                        0.dp
                    } else {
                        ((maxWidth - spacing.contentMaxWidth) / 2 - spacing.xs).coerceAtLeast(0.dp)
                    }
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.settings_title),
                            modifier = Modifier.padding(start = titleInset),
                        )
                    },
                    navigationIcon = {
                        // На широком окне раздел уже выбран в списке слева: стрелка дублирует навигацию.
                        if (showBackButton) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("settings_back_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.chat_back),
                                )
                            }
                        }
                    },
                )
            }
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
                    SettingsActionRow(
                        icon = Icons.Filled.Tune,
                        title = stringResource(R.string.settings_notification_channel),
                        subtitle = stringResource(R.string.settings_notification_channel_summary),
                        onClick = { openNotificationSettings(context) },
                        testTag = "settings_notification_channel",
                    )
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
        sims = uiState.sims,
        onDismiss = { openSheet = null },
        viewModel = viewModel,
    )
}

/** Один лист выбора за раз: строка применения закрывает его тем же нажатием. */
@Composable
private fun SettingsSheetHost(
    sheet: SettingsSheet?,
    settings: AppSettings,
    sims: List<SimInfo>,
    onDismiss: () -> Unit,
    viewModel: SettingsViewModel,
) {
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
    }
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

@StringRes
private fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }

private fun openNotificationSettings(context: Context) {
    val intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    context.startActivity(intent)
}

/** Системный диалог «добавить виджет на главный экран»: поддерживается не всеми лончерами. */
private fun requestPinnedWidget(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) return
    manager.requestPinAppWidget(ComponentName(context, MessagesWidgetProvider::class.java), null, null)
}
