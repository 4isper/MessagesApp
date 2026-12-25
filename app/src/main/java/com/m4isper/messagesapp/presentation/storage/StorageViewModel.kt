package com.m4isper.messagesapp.presentation.storage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import com.m4isper.messagesapp.domain.model.AutoBackupRestoreOutcome
import com.m4isper.messagesapp.domain.model.AutoBackupStatus
import com.m4isper.messagesapp.domain.model.PhotoCompressionResult
import com.m4isper.messagesapp.domain.model.StorageUsage
import com.m4isper.messagesapp.domain.model.ThreadStorage
import com.m4isper.messagesapp.domain.model.autoBackupStatus
import com.m4isper.messagesapp.domain.usecase.CompressMmsPhotosUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteAllMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteMmsAttachmentsUseCase
import com.m4isper.messagesapp.domain.usecase.LoadStorageUsageUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveAutoBackupHistoryUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.RestoreLatestAutoBackupUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Строка разбивки хранилища по чату. */
data class StorageChatRow(
    val threadId: Long,
    val title: String,
    val messageCount: Int,
    val attachmentBytes: Long,
    val photoCount: Int = 0,
    val photoBytes: Long = 0L,
)

/** Состояние экрана «Хранилище». */
data class StorageUiState(
    val loading: Boolean = true,
    val usage: StorageUsage = StorageUsage(),
    val chats: List<StorageChatRow> = emptyList(),
    val backup: AutoBackupStatus = AutoBackupStatus(),
    val history: List<AutoBackupRecord> = emptyList(),
)

/** Сводка по хранилищу сообщений, разбивка по чатам и очистка. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class StorageViewModel(
    observeConversations: ObserveConversationListUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    observeBackupHistory: ObserveAutoBackupHistoryUseCase,
    private val loadUsage: LoadStorageUsageUseCase,
    private val deleteAllMessages: DeleteAllMessagesUseCase,
    private val deleteMmsAttachments: DeleteMmsAttachmentsUseCase,
    private val compressMmsPhotos: CompressMmsPhotosUseCase,
    private val restoreLatestAutoBackup: RestoreLatestAutoBackupUseCase,
) : ViewModel() {
    private val usage = MutableStateFlow<StorageUsage?>(null)
    private val titles =
        observeConversations().map { list ->
            (list.active + list.archived + list.blocked + list.spam + list.locked)
                .associate { conversation -> conversation.threadId to conversation.title }
        }

    val uiState: StateFlow<StorageUiState> =
        combine(usage, titles, observeSettings(), observeBackupHistory()) { loaded, titleMap, settings, history ->
            if (loaded == null) {
                StorageUiState(loading = true, backup = autoBackupStatus(settings), history = history)
            } else {
                StorageUiState(
                    loading = false,
                    usage = loaded,
                    chats = loaded.threads.sortedWith(chatOrder).map { thread -> thread.toRow(titleMap) },
                    backup = autoBackupStatus(settings),
                    history = history,
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = StorageUiState(),
        )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            usage.value = runCatching { loadUsage() }.getOrDefault(StorageUsage())
        }
    }

    suspend fun deleteAll(): Boolean = runAction { deleteAllMessages() }

    suspend fun deleteAttachments(): Boolean = runAction { deleteMmsAttachments() }

    /** Пережимает фото MMS текущим пресетом качества из настроек и обновляет сводку. */
    suspend fun compressPhotos(): PhotoCompressionResult {
        val quality = observeSettings().first().mmsQuality
        val result = runCatching { compressMmsPhotos(quality) }.getOrDefault(PhotoCompressionResult(failed = 1))
        usage.value = runCatching { loadUsage() }.getOrDefault(StorageUsage())
        return result
    }

    /** Восстанавливает сообщения из свежей автокопии в выбранной папке и обновляет сводку. */
    suspend fun restoreLatest(
        password: String? = null,
        fileName: String? = null,
    ): AutoBackupRestoreOutcome {
        val outcome = restoreLatestAutoBackup(password, fileName)
        if (outcome is AutoBackupRestoreOutcome.Restored) refresh()
        return outcome
    }

    private suspend fun runAction(action: suspend () -> Boolean): Boolean {
        val ok = action()
        usage.value = runCatching { loadUsage() }.getOrDefault(StorageUsage())
        return ok
    }

    private fun ThreadStorage.toRow(titleMap: Map<Long, String>) =
        StorageChatRow(
            threadId = threadId,
            title = titleMap[threadId].orEmpty(),
            messageCount = messageCount,
            attachmentBytes = attachmentBytes,
            photoCount = photoCount,
            photoBytes = photoBytes,
        )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        val chatOrder =
            compareByDescending<ThreadStorage> { it.attachmentBytes }
                .thenByDescending { it.messageCount }
    }
}
