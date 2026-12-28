package com.m4isper.messagesapp.presentation.blocked

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.usecase.ObserveBlockedAddressesUseCase
import com.m4isper.messagesapp.domain.usecase.UnblockAddressUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BlockedUiState(
    val content: Loadable<List<String>> = Loadable.Loading,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class BlockedViewModel(
    observeBlockedAddresses: ObserveBlockedAddressesUseCase,
    private val unblockAddress: UnblockAddressUseCase,
) : ViewModel() {
    val uiState: StateFlow<BlockedUiState> =
        observeBlockedAddresses()
            .map<Set<String>, Loadable<List<String>>> { addresses -> Loadable.Content(addresses.sorted()) }
            .onStart { emit(Loadable.Loading) }
            .catch { emit(Loadable.Error(it)) }
            .map { content -> BlockedUiState(content = content) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = BlockedUiState(),
            )

    fun unblock(address: String) {
        viewModelScope.launch {
            unblockAddress(address)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
