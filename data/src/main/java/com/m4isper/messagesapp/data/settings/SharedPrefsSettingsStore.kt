package com.m4isper.messagesapp.data.settings

import android.content.Context
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.repository.SettingsStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Настройки в приватных SharedPreferences: один файл на всё приложение.
 * Состояние читается синхронно при создании и обновляется сразу после записи,
 * чтобы тема и переключатели не ждали диск.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsSettingsStore(
    context: Context,
) : SettingsStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeSettings(): Flow<AppSettings> = state

    override suspend fun setThemeMode(mode: ThemeMode) {
        update { it.copy(themeMode = mode) }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        update { it.copy(dynamicColor = enabled) }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        update { it.copy(notificationsEnabled = enabled) }
    }

    override suspend fun setDefaultSimId(subscriptionId: Int?) {
        update { it.copy(defaultSimId = subscriptionId) }
    }

    override suspend fun setAppLanguage(language: String) {
        update { it.copy(appLanguage = language) }
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        val current = state.value
        val next = transform(current)
        if (next == current) return
        write(next)
        state.value = next
    }

    private fun write(settings: AppSettings) {
        val editor =
            prefs
                .edit()
                .putString(KEY_THEME_MODE, settings.themeMode.name)
                .putBoolean(KEY_DYNAMIC_COLOR, settings.dynamicColor)
                .putBoolean(KEY_NOTIFICATIONS, settings.notificationsEnabled)
                .putString(KEY_APP_LANGUAGE, settings.appLanguage)
        val simId = settings.defaultSimId
        if (simId == null) editor.remove(KEY_DEFAULT_SIM) else editor.putInt(KEY_DEFAULT_SIM, simId)
        editor.apply()
    }

    private fun read(): AppSettings =
        AppSettings(
            themeMode = readThemeMode(),
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true),
            notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, true),
            defaultSimId = prefs.getInt(KEY_DEFAULT_SIM, NO_SIM).takeIf { it >= 0 },
            appLanguage = prefs.getString(KEY_APP_LANGUAGE, "").orEmpty(),
        )

    private fun readThemeMode(): ThemeMode {
        val stored = prefs.getString(KEY_THEME_MODE, null)
        return ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
    }

    private companion object {
        const val PREFS_NAME = "settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_DEFAULT_SIM = "default_sim_id"
        const val KEY_APP_LANGUAGE = "app_language"
        const val NO_SIM = -1
    }
}
