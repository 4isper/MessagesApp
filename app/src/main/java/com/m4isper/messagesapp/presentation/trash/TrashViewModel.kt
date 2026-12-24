package com.m4isper.messagesapp.presentation.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.model.TrashEntry
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.PruneOrphanChatDataUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Корзина удалённых чатов: список записей, восстановление и удаление навсегда. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class TrashViewModel(
    private val trash: TrashRepository,
    private val pruneOrphans: PruneOrphanChatDataUseCase,
) : ViewModel() {
    val entries: StateFlow<List<TrashEntry>> =
        trash
            .observeEntries()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    init {
        viewModelScope.launch { runCatching { trash.prune(System.currentTimeMillis()) } }
    }

    suspend fun restore(id: String): Boolean {
        val restored = trash.restore(id)
        if (restored) runCatching { pruneOrphans() }
        return restored
    }

    suspend fun remove(id: String) {
        trash.remove(id)
        runCatching { pruneOrphans() }
    }

    /** Безвозвратно очищает всю корзину и подчищает осиротевшие локальные данные чатов. */
    suspend fun clearAll() {
        trash.removeAll()
        runCatching { pruneOrphans() }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
