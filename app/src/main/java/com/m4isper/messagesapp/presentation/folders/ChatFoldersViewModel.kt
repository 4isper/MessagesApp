package com.m4isper.messagesapp.presentation.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.usecase.ObserveChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatFoldersUseCase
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

data class ChatFoldersUiState(
    val folders: ChatFolders = ChatFolders(),
)

/** Управление папками чатов: создание, переименование, порядок и удаление. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ChatFoldersViewModel(
    observeFolders: ObserveChatFoldersUseCase,
    private val setFolders: SetChatFoldersUseCase,
) : ViewModel() {
    val uiState: StateFlow<ChatFoldersUiState> =
        observeFolders()
            .map(::ChatFoldersUiState)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = ChatFoldersUiState(),
            )

    /** Создаёт папку с уникальным именем; пустые имена и дубли игнорируются. */
    fun create(name: String) {
        val cleaned = name.trim().take(ChatFolders.MAX_NAME_LENGTH)
        val current = uiState.value.folders
        val duplicate = current.folders.any { folder -> folder.name.equals(cleaned, ignoreCase = true) }
        if (cleaned.isEmpty() || duplicate || current.folders.size >= ChatFolders.MAX_FOLDERS) return
        update(current.copy(folders = current.folders + ChatFolder(UUID.randomUUID().toString(), cleaned)))
    }

    /** Переименовывает папку, не допуская пустое имя и дубль чужого имени. */
    fun rename(
        id: String,
        name: String,
    ) {
        val cleaned = name.trim().take(ChatFolders.MAX_NAME_LENGTH)
        val current = uiState.value.folders
        val duplicate =
            current.folders.any { folder -> folder.id != id && folder.name.equals(cleaned, ignoreCase = true) }
        if (cleaned.isEmpty() || duplicate) return
        update(
            current.copy(
                folders =
                    current.folders.map { folder ->
                        if (folder.id == id) folder.copy(name = cleaned) else folder
                    },
            ),
        )
    }

    /** Удаляет папку и снимает её со всех чатов. */
    fun delete(id: String) {
        val current = uiState.value.folders
        update(
            current.copy(
                folders = current.folders.filterNot { folder -> folder.id == id },
                assignments = current.assignments.filterValues { assigned -> assigned != id },
            ),
        )
    }

    /** Сдвигает папку вверх или вниз в порядке чипов. */
    fun move(
        id: String,
        up: Boolean,
    ) {
        val current = uiState.value.folders
        val index = current.folders.indexOfFirst { folder -> folder.id == id }
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in current.folders.indices) return
        val reordered = current.folders.toMutableList()
        val moved = reordered.removeAt(index)
        reordered.add(target, moved)
        update(current.copy(folders = reordered))
    }

    private fun update(next: ChatFolders) {
        viewModelScope.launch { setFolders(next) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
