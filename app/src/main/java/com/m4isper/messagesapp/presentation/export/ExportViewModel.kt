package com.m4isper.messagesapp.presentation.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.backup.TextExportOptions
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ExportFormat
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupXmlUseCase
import com.m4isper.messagesapp.domain.usecase.BuildHtmlExportUseCase
import com.m4isper.messagesapp.domain.usecase.BuildTextExportUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Состояние экрана экспорта: какие чаты выбраны (`null` — все), формат файла и поиск по списку. */
data class ExportUiState(
    val conversations: List<ConversationSummary> = emptyList(),
    val selectedIds: Set<Long>? = null,
    val format: ExportFormat = ExportFormat.JSON,
    val query: String = "",
    /** JSON только с настройками и правилами, без сообщений. */
    val settingsOnly: Boolean = false,
) {
    fun isSelected(threadId: Long): Boolean = selectedIds == null || threadId in selectedIds

    /** Чаты, попадающие под строку поиска; пустой запрос показывает весь список. */
    val visibleConversations: List<ConversationSummary>
        get() {
            val needle = query.trim().lowercase()
            if (needle.isEmpty()) return conversations
            return conversations.filter { conversation -> conversation.matches(needle) }
        }

    val allSelected: Boolean
        get() =
            selectedIds == null ||
                selectedIds.size == conversations.size &&
                selectedIds.containsAll(conversations.map { it.threadId })

    val selectionEmpty: Boolean
        get() = selectedIds != null && selectedIds.isEmpty()

    val selectedCount: Int
        get() = selectedIds?.size ?: conversations.size
}

/** Экран экспорта выбранных чатов в JSON, XML SMS Backup & Restore или читаемый TXT. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ExportViewModel(
    observeConversations: ObserveConversationListUseCase,
    private val buildBackupJson: BuildBackupJsonUseCase,
    private val buildBackupXml: BuildBackupXmlUseCase,
    private val buildTextExport: BuildTextExportUseCase,
    private val buildHtmlExport: BuildHtmlExportUseCase,
) : ViewModel() {
    private val selectedIds = MutableStateFlow<Set<Long>?>(null)
    private val format = MutableStateFlow(ExportFormat.JSON)
    private val query = MutableStateFlow("")
    private val settingsOnly = MutableStateFlow(false)
    private val conversations =
        observeConversations()
            .map { list -> (list.active + list.archived).sortedByDescending { item -> item.dateMillis } }

    val uiState: StateFlow<ExportUiState> =
        combine(conversations, selectedIds, format, query, settingsOnly) { list, selected, chosenFormat, filter, only ->
            ExportUiState(
                conversations = list,
                selectedIds = selected,
                format = chosenFormat,
                query = filter,
                settingsOnly = only && chosenFormat == ExportFormat.JSON,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ExportUiState(),
        )

    fun setFormat(value: ExportFormat) {
        format.value = value
        if (value != ExportFormat.JSON) settingsOnly.value = false
    }

    /** Экспортировать только настройки и правила без сообщений (только JSON). */
    fun setSettingsOnly(enabled: Boolean) {
        settingsOnly.value = enabled && format.value == ExportFormat.JSON
    }

    fun setQuery(value: String) {
        query.value = value
    }

    /** Оставляет выбранными только переданные ветки: переход «Экспортировать чат» из диалога. */
    fun selectOnly(threadIds: Set<Long>) {
        selectedIds.value = threadIds
    }

    fun toggleAll() {
        val all =
            uiState.value.conversations
                .map { it.threadId }
                .toSet()
        val current = selectedIds.value
        selectedIds.value = if (current == null || current == all) emptySet() else null
    }

    fun toggleThread(threadId: Long) {
        val all =
            uiState.value.conversations
                .map { it.threadId }
                .toSet()
        val current = selectedIds.value ?: all
        selectedIds.value = if (threadId in current) current - threadId else current + threadId
    }

    /** Строит содержимое файла для выбранных веток (`null` — все переписки) в выбранном формате. */
    suspend fun buildContent(
        threadIds: Set<Long>?,
        chosenFormat: ExportFormat,
        textOptions: TextExportOptions,
        settingsOnly: Boolean = false,
    ): String =
        when (chosenFormat) {
            ExportFormat.JSON ->
                if (settingsOnly) buildBackupJson.buildPreferencesOnly() else buildBackupJson(threadIds)
            ExportFormat.SMS_BACKUP_XML -> buildBackupXml(threadIds)
            ExportFormat.TEXT ->
                buildTextExport(
                    conversations = selectedConversations(threadIds),
                    exportedAtMillis = System.currentTimeMillis(),
                    options = textOptions,
                )
            ExportFormat.HTML ->
                buildHtmlExport(
                    conversations = selectedConversations(threadIds),
                    exportedAtMillis = System.currentTimeMillis(),
                    options = textOptions,
                )
        }

    private fun selectedConversations(threadIds: Set<Long>?): List<ConversationSummary> {
        val all = uiState.value.conversations
        return if (threadIds == null) all else all.filter { it.threadId in threadIds }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

private fun ConversationSummary.matches(needle: String): Boolean =
    title.lowercase().contains(needle) ||
        participants.any { participant ->
            participant.address.lowercase().contains(needle) ||
                participant.displayName
                    .orEmpty()
                    .lowercase()
                    .contains(needle)
        }
