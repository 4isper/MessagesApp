package com.m4isper.messagesapp.presentation.forward

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.normalizeSpamPattern
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import com.m4isper.messagesapp.domain.usecase.ObserveForwardRulesUseCase
import com.m4isper.messagesapp.domain.usecase.SetForwardRulesUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class ForwardRulesUiState(
    val rules: ForwardRules = ForwardRules(),
)

/** Правила пересылки входящих SMS и MMS: добавление, включение/выключение и удаление правил. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ForwardRulesViewModel(
    observeRules: ObserveForwardRulesUseCase,
    private val setRules: SetForwardRulesUseCase,
) : ViewModel() {
    val uiState: StateFlow<ForwardRulesUiState> =
        observeRules()
            .map(::ForwardRulesUiState)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = ForwardRulesUiState(),
            )

    /** Добавляет правило: маска (с `*`) и/или слово, адресат с цифрами; пустые поля игнорируются. */
    fun addRule(
        sourcePattern: String,
        keyword: String,
        target: String,
        simChoice: ForwardSimChoice = ForwardSimChoice.INCOMING,
    ) {
        val rawPattern = sourcePattern.trim()
        val mask = if (rawPattern.isEmpty()) "" else normalizeSpamPattern(rawPattern) ?: return
        val word = keyword.trim()
        val to = target.trim()
        if ((mask.isEmpty() && word.isEmpty()) || to.none(Char::isDigit)) return
        val rule =
            ForwardRule(
                id = UUID.randomUUID().toString(),
                sourcePattern = mask,
                keyword = word,
                target = to,
                simChoice = simChoice,
            )
        update { rules -> rules.copy(rules = rules.rules + rule) }
    }

    /** Включает или выключает правило, не удаляя его. */
    fun setEnabled(
        id: String,
        enabled: Boolean,
    ) {
        update { rules ->
            rules.copy(rules = rules.rules.map { rule -> if (rule.id == id) rule.copy(enabled = enabled) else rule })
        }
    }

    fun removeRule(id: String) {
        update { rules -> rules.copy(rules = rules.rules.filterNot { rule -> rule.id == id }) }
    }

    private fun update(transform: (ForwardRules) -> ForwardRules) {
        val next = transform(uiState.value.rules)
        viewModelScope.launch { setRules(next) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
