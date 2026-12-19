package com.m4isper.messagesapp.presentation.settings

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.BuildConfig
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.sim.resolveSimChoice
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.settings.components.SettingsActionRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsRadioRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsSectionTitle
import com.m4isper.messagesapp.presentation.settings.components.SettingsSwitchRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsValueRow
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/**
 * Настройки: оформление (тема и цвета обоев), уведомления, SIM по умолчанию
 * для новых диалогов и версия приложения. Всё хранится только на устройстве.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.chat_back),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        ReadingColumn {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = spacing.xl),
            ) {
                AppearanceSection(
                    settings = uiState.settings,
                    onThemeChange = viewModel::chooseTheme,
                    onDynamicColorChange = viewModel::setDynamicColor,
                )
                NotificationsSection(
                    settings = uiState.settings,
                    onNotificationsChange = { enabled ->
                        viewModel.setNotificationsEnabled(enabled)
                        // Выключили — убираем уже показанные уведомления из шторки.
                        if (!enabled) IncomingSmsNotifier.cancelAll(context)
                    },
                    onOpenSystemSettings = { openNotificationSettings(context) },
                )
                if (uiState.sims.size > 1) {
                    DefaultSimSection(
                        sims = uiState.sims,
                        defaultSimId = uiState.settings.defaultSimId,
                        onChoose = viewModel::chooseDefaultSim,
                    )
                }
                AboutSection()
            }
        }
    }
}

@Composable
private fun AppearanceSection(
    settings: AppSettings,
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
) {
    val spacing = LocalSpacing.current
    SettingsSectionTitle(stringResource(R.string.settings_section_appearance))
    Text(
        text = stringResource(R.string.settings_theme_title),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = spacing.l, vertical = spacing.xs),
    )
    ThemeMode.entries.forEach { mode ->
        SettingsRadioRow(
            title = stringResource(mode.labelRes()),
            selected = settings.themeMode == mode,
            onClick = { onThemeChange(mode) },
        )
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = spacing.s))
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    SettingsSwitchRow(
        title = stringResource(R.string.settings_dynamic_color_title),
        subtitle = stringResource(R.string.settings_dynamic_color_summary),
        checked = settings.dynamicColor && dynamicSupported,
        enabled = dynamicSupported,
        onCheckedChange = onDynamicColorChange,
    )
}

@Composable
private fun NotificationsSection(
    settings: AppSettings,
    onNotificationsChange: (Boolean) -> Unit,
    onOpenSystemSettings: () -> Unit,
) {
    SettingsSectionTitle(stringResource(R.string.settings_section_notifications))
    SettingsSwitchRow(
        title = stringResource(R.string.settings_notifications_title),
        subtitle = stringResource(R.string.settings_notifications_summary),
        checked = settings.notificationsEnabled,
        onCheckedChange = onNotificationsChange,
    )
    SettingsActionRow(
        title = stringResource(R.string.settings_notification_channel),
        subtitle = stringResource(R.string.settings_notification_channel_summary),
        onClick = onOpenSystemSettings,
    )
}

@Composable
private fun DefaultSimSection(
    sims: List<SimInfo>,
    defaultSimId: Int?,
    onChoose: (Int?) -> Unit,
) {
    val activeDefaultId = resolveSimChoice(defaultSimId, sims)
    SettingsSectionTitle(stringResource(R.string.settings_section_default_sim))
    SettingsRadioRow(
        title = stringResource(R.string.settings_default_sim_system),
        subtitle = stringResource(R.string.settings_default_sim_system_summary),
        selected = activeDefaultId == null,
        onClick = { onChoose(null) },
    )
    sims.forEachIndexed { index, sim ->
        SettingsRadioRow(
            title = sim.label.ifBlank { stringResource(R.string.chat_sim_fallback, index + 1) },
            subtitle = sim.carrierName.takeIf { it.isNotBlank() && it != sim.label },
            selected = activeDefaultId == sim.subscriptionId,
            onClick = { onChoose(sim.subscriptionId) },
        )
    }
}

@Composable
private fun AboutSection() {
    val spacing = LocalSpacing.current
    SettingsSectionTitle(stringResource(R.string.settings_section_about))
    SettingsValueRow(
        title = stringResource(R.string.settings_version_title),
        value = BuildConfig.VERSION_NAME,
    )
    Text(
        text = stringResource(R.string.settings_about_privacy),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = spacing.l, vertical = spacing.s),
    )
}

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
