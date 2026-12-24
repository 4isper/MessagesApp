package com.m4isper.messagesapp.presentation.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.model.BackupFormat
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupXmlUseCase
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

/** Состояние экрана экспорта: какие чаты выбраны (`null` — все) и формат файла. */
data class ExportUiState(
    val conversations: List<ConversationSummary> = emptyList(),
    val selectedIds: Set<Long>? = null,
    val format: BackupFormat = BackupFormat.JSON,
) {
    fun isSelected(threadId: Long): Boolean = selectedIds == null || threadId in selectedIds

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

/** Экран экспорта выбранных чатов в JSON или XML SMS Backup & Restore. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ExportViewModel(
    observeConversations: ObserveConversationListUseCase,
    private val buildBackupJson: BuildBackupJsonUseCase,
    private val buildBackupXml: BuildBackupXmlUseCase,
) : ViewModel() {
    private val selectedIds = MutableStateFlow<Set<Long>?>(null)
    private val format = MutableStateFlow(BackupFormat.JSON)
    private val conversations =
        observeConversations()
            .map { list -> (list.active + list.archived).sortedByDescending { item -> item.dateMillis } }

    val uiState: StateFlow<ExportUiState> =
        combine(conversations, selectedIds, format) { list, selected, chosenFormat ->
            ExportUiState(conversations = list, selectedIds = selected, format = chosenFormat)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ExportUiState(),
        )

    fun setFormat(value: BackupFormat) {
        format.value = value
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
        chosenFormat: BackupFormat,
    ): String =
        when (chosenFormat) {
            BackupFormat.JSON -> buildBackupJson(threadIds)
            BackupFormat.SMS_BACKUP_XML -> buildBackupXml(threadIds)
        }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
