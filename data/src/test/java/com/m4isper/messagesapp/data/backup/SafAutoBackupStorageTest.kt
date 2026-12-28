package com.m4isper.messagesapp.data.backup

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.core.os.BundleCompat
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/** Мини-провайдер SAF в памяти: дерево `primary:Download` с файлами на диске. */
private class FakeDocumentsProvider : ContentProvider() {
    val namesById = linkedMapOf<String, String>()
    val filesById = linkedMapOf<String, File>()
    var failCreate = false
    lateinit var dir: File
    private var counter = 0

    override fun onCreate(): Boolean {
        dir = File(requireNotNull(context).cacheDir, "saf-backup-test").apply { mkdirs() }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ): Cursor {
        val cursor =
            MatrixCursor(
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ),
            )
        namesById.forEach { (id, name) -> cursor.addRow(arrayOf<Any>(id, name)) }
        return cursor
    }

    override fun call(
        method: String,
        arg: String?,
        extras: Bundle?,
    ): Bundle {
        val bundle = Bundle()
        when (method) {
            METHOD_CREATE_DOCUMENT -> {
                if (failCreate) return bundle
                val title = extras?.getString(EXTRA_TITLE).orEmpty()
                val id = "doc-${counter++}"
                val file = File(dir, id).apply { writeBytes(ByteArray(0)) }
                namesById[id] = title
                filesById[id] = file
                val parent = extras?.let { BundleCompat.getParcelable(it, EXTRA_URI, Uri::class.java) }
                val uri = DocumentsContract.buildDocumentUriUsingTree(parent!!, id)
                bundle.putParcelable(EXTRA_URI, uri)
            }
            METHOD_DELETE_DOCUMENT -> {
                val document = extras?.let { BundleCompat.getParcelable(it, EXTRA_URI, Uri::class.java) }
                val id = DocumentsContract.getDocumentId(document!!)
                namesById.remove(id)
                filesById.remove(id)?.delete()
                bundle.putBoolean(EXTRA_RESULT, true)
            }
        }
        return bundle
    }

    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor {
        val file = filesById.getValue(DocumentsContract.getDocumentId(uri))
        val flags =
            if (mode.contains('w') || mode.contains('t')) {
                ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_READ_WRITE or
                    ParcelFileDescriptor.MODE_TRUNCATE
            } else {
                ParcelFileDescriptor.MODE_READ_ONLY
            }
        return ParcelFileDescriptor.open(file, flags)
    }

    override fun getType(uri: Uri): String = "application/json"

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<String>?,
    ): Int = 0

    companion object {
        const val METHOD_CREATE_DOCUMENT = "android:createDocument"
        const val METHOD_DELETE_DOCUMENT = "android:deleteDocument"

        // Скрытые константы DocumentsContract, которые фреймворк кладёт в extras вызова провайдеру.
        const val EXTRA_TITLE = "_display_name"
        const val EXTRA_URI = "uri"
        const val EXTRA_RESULT = "result"
    }
}

@RunWith(RobolectricTestRunner::class)
class SafAutoBackupStorageTest {
    private val context = RuntimeEnvironment.getApplication()
    private val storage = SafAutoBackupStorage(context)
    private val treeUri = "content://$AUTHORITY/tree/primary%3ADownload"
    private lateinit var provider: FakeDocumentsProvider

    @Before
    fun setUp() {
        provider = Robolectric.setupContentProvider(FakeDocumentsProvider::class.java, AUTHORITY)
    }

    private fun savedNames(): List<String> = provider.namesById.values.toList()

    @Test
    fun `save writes the json file into the picked folder`() =
        runBlocking {
            val ok = storage.save(treeUri, "messages-auto-backup-20261223-090507.json", """{"messages":[]}""")

            assertTrue(ok)
            val id =
                provider.namesById.entries
                    .single { it.value == "messages-auto-backup-20261223-090507.json" }
                    .key
            assertEquals("""{"messages":[]}""", provider.filesById.getValue(id).readText())
        }

    @Test
    fun `rotation deletes older auto backups and keeps foreign files`() =
        runBlocking {
            listOf(
                "messages-auto-backup-20261218-090000.json",
                "messages-auto-backup-20261219-090000.json",
                "messages-auto-backup-20261220-090000.json",
                "messages-auto-backup-20261221-090000.json",
                "messages-auto-backup-20261222-090000.json",
                "notes.json",
            ).forEach { name ->
                val id = "seed-${provider.namesById.size}"
                provider.namesById[id] = name
                provider.filesById[id] = File(provider.dir, id).apply { writeText("{}") }
            }

            val ok = storage.save(treeUri, "messages-auto-backup-20261223-090000.json", "{}")

            assertTrue(ok)
            val remaining = savedNames().sorted()
            assertEquals(6, remaining.size)
            assertEquals(
                listOf(
                    "messages-auto-backup-20261219-090000.json",
                    "messages-auto-backup-20261220-090000.json",
                    "messages-auto-backup-20261221-090000.json",
                    "messages-auto-backup-20261222-090000.json",
                    "messages-auto-backup-20261223-090000.json",
                    "notes.json",
                ),
                remaining,
            )
            assertEquals(6, provider.filesById.size)
            assertTrue(
                provider.dir
                    .listFiles()
                    .orEmpty()
                    .none { it.name == "seed-0" },
            )
        }

    @Test
    fun `failed document creation reports false and leaves existing copies untouched`() =
        runBlocking {
            provider.failCreate = true

            val ok = storage.save(treeUri, "messages-auto-backup-20261223-090000.json", "{}")

            assertFalse(ok)
            assertTrue(savedNames().isEmpty())
            assertNull(provider.filesById.values.firstOrNull())
        }

    @Test
    fun `uri without a tree grants nothing and reports false`() =
        runBlocking {
            val ok = storage.save("content://$AUTHORITY/document/primary%3ADownload", "backup.json", "{}")

            assertFalse(ok)
            assertTrue(savedNames().isEmpty())
        }

    @Test
    fun `read latest returns the newest auto backup content and ignores foreign files`() =
        runBlocking {
            seed("messages-auto-backup-20261222-090000.json", """{"messages":["old"]}""")
            seed("messages-auto-backup-20261223-090000.json", """{"messages":["new"]}""")
            seed("notes.json", "notes")

            val latest = storage.readLatest(treeUri)

            assertEquals("messages-auto-backup-20261223-090000.json", latest?.fileName)
            assertEquals("""{"messages":["new"]}""", latest?.content)
        }

    @Test
    fun `read returns a specific backup by file name and null when missing`() =
        runBlocking {
            seed("messages-auto-backup-20261222-090000.json", """{"messages":["old"]}""")
            seed("messages-auto-backup-20261223-090000.json", """{"messages":["new"]}""")

            val chosen = storage.read(treeUri, "messages-auto-backup-20261222-090000.json")

            assertEquals("messages-auto-backup-20261222-090000.json", chosen?.fileName)
            assertEquals("""{"messages":["old"]}""", chosen?.content)
            assertNull(storage.read(treeUri, "messages-auto-backup-20260101-090000.json"))
        }

    @Test
    fun `read latest reports null for missing copies or non-tree uri`() =
        runBlocking {
            seed("notes.json", "notes")

            assertNull(storage.readLatest(treeUri))
            assertNull(storage.readLatest("content://$AUTHORITY/document/primary%3ADownload"))
        }

    private fun seed(
        name: String,
        content: String,
    ) {
        val id = "seed-${provider.namesById.size}"
        provider.namesById[id] = name
        provider.filesById[id] = File(provider.dir, id).apply { writeText(content) }
    }

    private companion object {
        const val AUTHORITY = "com.m4isper.messagesapp.test.documents"
    }
}
