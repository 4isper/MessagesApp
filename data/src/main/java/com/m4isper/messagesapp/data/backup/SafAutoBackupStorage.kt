package com.m4isper.messagesapp.data.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.m4isper.messagesapp.domain.backup.latestAutoBackupFile
import com.m4isper.messagesapp.domain.backup.staleAutoBackupFiles
import com.m4isper.messagesapp.domain.model.AutoBackupSnapshot
import com.m4isper.messagesapp.domain.repository.AutoBackupStorage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Автокопии в папке SAF, выбранной через OpenDocumentTree: пишет JSON через
 * DocumentsContract и после успешной записи удаляет старые автокопии,
 * оставляя последние [com.m4isper.messagesapp.domain.model.AutoBackup.KEEP_FILES].
 * Чужие файлы в папке не трогает. Нет доступа к папке — возвращает false.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SafAutoBackupStorage(
    context: Context,
) : AutoBackupStorage {
    private val resolver: ContentResolver = context.applicationContext.contentResolver

    override suspend fun save(
        folderUri: String,
        fileName: String,
        content: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            runCatching { write(folderUri, fileName, content) }.getOrDefault(false)
        }

    override suspend fun readLatest(folderUri: String): AutoBackupSnapshot? =
        withContext(Dispatchers.IO) {
            runCatching { readLatestOrNull(folderUri) }.getOrNull()
        }

    override suspend fun read(
        folderUri: String,
        fileName: String,
    ): AutoBackupSnapshot? =
        withContext(Dispatchers.IO) {
            runCatching { readNamedOrNull(folderUri, fileName) }.getOrNull()
        }

    private fun readNamedOrNull(
        folderUri: String,
        fileName: String,
    ): AutoBackupSnapshot? {
        val tree = Uri.parse(folderUri)
        val parentId = DocumentsContract.getTreeDocumentId(tree)
        val byName = listChildren(DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId))
        val documentId = byName[fileName] ?: return null
        val content = readContent(DocumentsContract.buildDocumentUriUsingTree(tree, documentId))
        return if (content != null) AutoBackupSnapshot(fileName, content) else null
    }

    private fun readLatestOrNull(folderUri: String): AutoBackupSnapshot? {
        val tree = Uri.parse(folderUri)
        val parentId = DocumentsContract.getTreeDocumentId(tree)
        val byName = listChildren(DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId))
        val name = latestAutoBackupFile(byName.keys.toList())
        val documentId = name?.let(byName::get)
        val content = documentId?.let { id -> readContent(DocumentsContract.buildDocumentUriUsingTree(tree, id)) }
        return if (name != null && content != null) AutoBackupSnapshot(name, content) else null
    }

    private fun readContent(document: Uri): String? =
        resolver.openInputStream(document)?.use { stream -> stream.readBytes().toString(Charsets.UTF_8) }

    private fun write(
        folderUri: String,
        fileName: String,
        content: String,
    ): Boolean {
        val tree = Uri.parse(folderUri)
        val parentId = DocumentsContract.getTreeDocumentId(tree)
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, parentId)
        val created = DocumentsContract.createDocument(resolver, parent, MIME_JSON, fileName)
        val written = created != null && writeContent(created, content)
        if (written) rotate(tree, DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId))
        return written
    }

    private fun writeContent(
        document: Uri,
        content: String,
    ): Boolean =
        resolver.openOutputStream(document, "wt")?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            true
        } ?: false

    private fun rotate(
        tree: Uri,
        children: Uri,
    ) {
        val byName = listChildren(children)
        staleAutoBackupFiles(byName.keys.toList()).forEach { stale ->
            byName[stale]?.let { id ->
                DocumentsContract.deleteDocument(
                    resolver,
                    DocumentsContract.buildDocumentUriUsingTree(tree, id),
                )
            }
        }
    }

    private fun listChildren(children: Uri): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val projection =
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            )
        resolver.query(children, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                if (id != null && name != null) result[name] = id
            }
        }
        return result
    }

    private companion object {
        const val MIME_JSON = "application/json"
    }
}
