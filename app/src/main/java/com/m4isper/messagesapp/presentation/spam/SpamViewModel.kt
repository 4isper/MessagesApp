package com.m4isper.messagesapp.presentation.spam

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.normalizeSpamPattern
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.usecase.BlockConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSpamRulesUseCase
import com.m4isper.messagesapp.domain.usecase.SetSpamAddressUseCase
import com.m4isper.messagesapp.domain.usecase.SetSpamRulesUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SpamUiState(
    val conversations: List<ConversationSummary> = emptyList(),
    val rules: SpamRules = SpamRules(),
)

@Suppress("TooManyFunctions") // У экрана спама и его правил своя функция на каждое действие.
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class SpamViewModel(
    observeConversationList: ObserveConversationListUseCase,
    observeSpamRules: ObserveSpamRulesUseCase,
    private val setSpamRules: SetSpamRulesUseCase,
    private val setSpamAddress: SetSpamAddressUseCase,
    private val blockConversation: BlockConversationUseCase,
) : ViewModel() {
    val uiState: StateFlow<SpamUiState> =
        combine(
            observeConversationList()
                .map { list -> list.spam }
                .onStart { emit(emptyList()) }
                .catch { emit(emptyList()) },
            observeSpamRules()
                .onStart { emit(SpamRules()) }
                .catch { emit(SpamRules()) },
        ) { conversations, rules -> SpamUiState(conversations = conversations, rules = rules) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = SpamUiState(),
            )

    /** «Не спам»: убирает отправителя из папки, диалог возвращается в обычный список. */
    fun notSpam(address: String) {
        viewModelScope.launch { setSpamAddress(address, spam = false) }
    }

    /** «Заблокировать»: снимает пометку спама и блокирует всех участников диалога. */
    fun block(conversation: ConversationSummary) {
        viewModelScope.launch {
            conversation.participants.forEach { participant -> setSpamAddress(participant.address, spam = false) }
            blockConversation(conversation)
        }
    }

    fun setUnknownSenders(enabled: Boolean) {
        updateRules { rules -> rules.copy(filterUnknownSenders = enabled) }
    }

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

    private fun updateRules(transform: (SpamRules) -> SpamRules) {
        val next = transform(uiState.value.rules)
        viewModelScope.launch { setSpamRules(next) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
