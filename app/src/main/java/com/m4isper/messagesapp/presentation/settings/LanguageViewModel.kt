package com.m4isper.messagesapp.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LanguageUiState(
    val language: String = "",
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class LanguageViewModel(
    observeSettings: ObserveSettingsUseCase,
    private val coordinator: AppLanguageCoordinator,
) : ViewModel() {
    val uiState: StateFlow<LanguageUiState> =
        observeSettings()
            .map { settings -> LanguageUiState(language = settings.appLanguage) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = LanguageUiState(),
            )

    /** Ниже Android 13 экран пересоздаёт окно сам: система язык не применяет. */
    val restartRequired: Boolean
        get() = coordinator.restartRequired

    fun chooseLanguage(language: String) {
        viewModelScope.launch { coordinator.set(language) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
