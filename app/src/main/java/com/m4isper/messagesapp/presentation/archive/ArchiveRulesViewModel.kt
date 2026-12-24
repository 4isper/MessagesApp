package com.m4isper.messagesapp.presentation.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.normalizeSpamPattern
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.usecase.ObserveArchiveRulesUseCase
import com.m4isper.messagesapp.domain.usecase.SetArchiveRulesUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ArchiveRulesUiState(
    val rules: ArchiveRules = ArchiveRules(),
)

/** Правила тихой архивации: ключевые слова и маски номеров. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ArchiveRulesViewModel(
    observeRules: ObserveArchiveRulesUseCase,
    private val setRules: SetArchiveRulesUseCase,
) : ViewModel() {
    val uiState: StateFlow<ArchiveRulesUiState> =
        observeRules()
            .map(::ArchiveRulesUiState)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = ArchiveRulesUiState(),
            )

    fun addKeyword(word: String) {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) return
        updateRules { rules -> rules.copy(keywords = rules.keywords + trimmed) }
    }

    fun removeKeyword(word: String) {
        updateRules { rules -> rules.copy(keywords = rules.keywords - word) }
    }

    fun addPattern(pattern: String) {
        val mask = normalizeSpamPattern(pattern) ?: return
        updateRules { rules -> rules.copy(patterns = rules.patterns + mask) }
    }

    fun removePattern(pattern: String) {
        val mask = normalizeSpamPattern(pattern) ?: pattern
        updateRules { rules -> rules.copy(patterns = rules.patterns - mask) }
    }

    private fun updateRules(transform: (ArchiveRules) -> ArchiveRules) {
        val next = transform(uiState.value.rules)
        viewModelScope.launch { setRules(next) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
