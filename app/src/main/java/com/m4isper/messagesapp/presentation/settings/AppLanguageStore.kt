package com.m4isper.messagesapp.presentation.settings

import android.content.Context
import androidx.core.content.edit
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Язык приложения для обёртки контекста до создания Activity: поэтому он
 * лежит отдельно от основных настроек и читается синхронно при старте.
 */
interface AppLanguageStore {
    /** Код языка (BCP-47) или пусто, когда язык берётся из системы. */
    var language: String
}

/** Реализация на обычных настройках: значение читается синхронно при старте Activity. */
@Inject
@SingleIn(AppScope::class)
class SharedPrefsAppLanguageStore(
    context: Context,
) : AppLanguageStore {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override var language: String
        get() = preferences.getString(KEY_LANGUAGE, "").orEmpty()
        set(value) {
            preferences.edit { putString(KEY_LANGUAGE, value) }
        }

    private companion object {
        const val PREFERENCES_NAME = "app_language"
        const val KEY_LANGUAGE = "language"
    }
}
