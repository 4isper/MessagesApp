package com.m4isper.messagesapp.presentation.settings

import android.os.Build
import com.m4isper.messagesapp.domain.usecase.SetAppLanguageUseCase
import dev.zacsweers.metro.Inject

/**
 * Язык приложения: хранится и в настройках, и в отдельном быстром хранилище —
 * он нужен до запуска Activity. На Android 13+ выбор зеркалится в систему,
 * чтобы системная страница «Язык приложения» показывала то же самое.
 */
@Inject
class AppLanguageCoordinator(
    private val setLanguage: SetAppLanguageUseCase,
    private val languageStore: SharedPrefsAppLanguageStore,
    private val system: LocaleManagerSystemAppLanguage,
) {
    /** Ниже Android 13 язык применяет только ручное пересоздание окна. */
    val restartRequired: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU

    /** Сохраняет выбранный язык: быстрое хранилище, настройки и зеркало в систему. */
    suspend fun set(language: String) {
        languageStore.language = language
        setLanguage(language)
        system.set(language)
    }
}
