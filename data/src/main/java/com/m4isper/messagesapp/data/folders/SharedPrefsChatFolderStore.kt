package com.m4isper.messagesapp.data.folders

import android.content.Context
import android.util.Log
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.repository.ChatFolderStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Папки чатов и назначения веток в приватных SharedPreferences (JSON-объект). */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsChatFolderStore(
    context: Context,
) : ChatFolderStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override fun observeFolders(): Flow<ChatFolders> = state

    override suspend fun setFolders(folders: ChatFolders) {
        val normalized = folders.normalized()
        if (normalized == state.value) return
        persist(normalized)
        state.value = normalized
    }

    override suspend fun prune(existingThreadIds: Set<Long>) {
        val current = state.value
        val validFolderIds = current.folders.map { folder -> folder.id }.toSet()
        val next =
            current.copy(
                assignments =
                    current.assignments.filter { (threadId, folderId) ->
                        threadId in existingThreadIds && folderId in validFolderIds
                    },
            )
        if (next == current) return
        persist(next)
        state.value = next
    }

    private fun persist(folders: ChatFolders) {
        val root =
            JSONObject().apply {
                put(
                    FIELD_FOLDERS,
                    JSONArray().apply {
                        folders.folders.forEach { folder ->
                            put(
                                JSONObject().apply {
                                    put(FIELD_ID, folder.id)
                                    put(FIELD_NAME, folder.name)
                                },
                            )
                        }
                    },
                )
                put(
                    FIELD_ASSIGNMENTS,
                    JSONObject().apply {
                        folders.assignments.forEach { (threadId, folderId) -> put(threadId.toString(), folderId) }
                    },
                )
            }
        prefs.edit().putString(KEY_DATA, root.toString()).apply()
    }

    private fun read(): ChatFolders {
        val raw = prefs.getString(KEY_DATA, null) ?: return ChatFolders()
        return runCatching {
            val root = JSONObject(raw)
            val folders = foldersOf(root.optJSONArray(FIELD_FOLDERS))
            val folderIds = folders.map { folder -> folder.id }.toSet()
            val assignments = assignmentsOf(root.optJSONObject(FIELD_ASSIGNMENTS), folderIds)
            ChatFolders(folders, assignments).normalized()
        }.onFailure { error -> Log.w(TAG, "Ignoring corrupt chat folders", error) }
            .getOrDefault(ChatFolders())
    }

    private fun foldersOf(array: JSONArray?): List<ChatFolder> {
        if (array == null) return emptyList()
        return (0 until array.length())
            .mapNotNull { index -> folderOf(array.optJSONObject(index)) }
            .distinctBy { folder -> folder.id }
            .take(ChatFolders.MAX_FOLDERS)
    }

    private fun folderOf(item: JSONObject?): ChatFolder? {
        val fields = item ?: return null
        val id = fields.optString(FIELD_ID).takeIf { it.isNotBlank() }
        val name = fields.optString(FIELD_NAME).trim().take(ChatFolders.MAX_NAME_LENGTH)
        return if (id != null && name.isNotEmpty()) ChatFolder(id = id, name = name) else null
    }

    private fun assignmentsOf(
        obj: JSONObject?,
        folderIds: Set<String>,
    ): Map<Long, String> {
        if (obj == null) return emptyMap()
        return obj
            .keys()
            .asSequence()
            .mapNotNull { key ->
                val threadId = key.toLongOrNull() ?: return@mapNotNull null
                val folderId = obj.optString(key).takeIf { it in folderIds } ?: return@mapNotNull null
                threadId to folderId
            }.toMap()
    }

    private companion object {
        const val TAG = "ChatFolders"
        const val PREFS_NAME = "chat_folders"
        const val KEY_DATA = "data_json"
        const val FIELD_FOLDERS = "folders"
        const val FIELD_ASSIGNMENTS = "assignments"
        const val FIELD_ID = "id"
        const val FIELD_NAME = "name"
    }
}

private fun ChatFolders.normalized(): ChatFolders {
    val validIds = folders.map { folder -> folder.id }.toSet()
    return copy(
        folders = folders.distinctBy { folder -> folder.id }.take(ChatFolders.MAX_FOLDERS),
        assignments = assignments.filterValues { folderId -> folderId in validIds },
    )
}
