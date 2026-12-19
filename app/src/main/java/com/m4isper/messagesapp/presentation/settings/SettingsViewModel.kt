package com.m4isper.messagesapp.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.SetDefaultSimIdUseCase
import com.m4isper.messagesapp.domain.usecase.SetDynamicColorUseCase
import com.m4isper.messagesapp.domain.usecase.SetNotificationsEnabledUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeEndActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeStartActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetThemeModeUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val sims: List<SimInfo> = emptyList(),
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class SettingsViewModel(
    observeSettings: ObserveSettingsUseCase,
    loadSims: LoadSimsUseCase,
    private val setThemeModeUseCase: SetThemeModeUseCase,
    private val setDynamicColorUseCase: SetDynamicColorUseCase,
    private val setNotificationsEnabledUseCase: SetNotificationsEnabledUseCase,
    private val setDefaultSimIdUseCase: SetDefaultSimIdUseCase,
    private val setSwipeStartActionUseCase: SetSwipeStartActionUseCase,
    private val setSwipeEndActionUseCase: SetSwipeEndActionUseCase,
) : ViewModel() {
    private val sims = MutableStateFlow<List<SimInfo>>(emptyList())

    val uiState: StateFlow<SettingsUiState> =
        combine(observeSettings(), sims) { settings, availableSims ->
            SettingsUiState(settings = settings, sims = availableSims)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SettingsUiState(),
        )

    init {
        viewModelScope.launch { sims.value = loadSims() }
    }

    fun chooseTheme(mode: ThemeMode) {
        viewModelScope.launch { setThemeModeUseCase(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { setDynamicColorUseCase(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { setNotificationsEnabledUseCase(enabled) }
    }

    fun chooseDefaultSim(subscriptionId: Int?) {
        viewModelScope.launch { setDefaultSimIdUseCase(subscriptionId) }
    }

    /** Действие свайпа от начала строки: архив, удаление, блокировка, прочтение или «нет действия». */
    fun onSwipeStartSelected(action: SwipeAction) {
        viewModelScope.launch { setSwipeStartActionUseCase(action) }
    }

    /** Действие свайпа от конца строки. */
    fun onSwipeEndSelected(action: SwipeAction) {
        viewModelScope.launch { setSwipeEndActionUseCase(action) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
