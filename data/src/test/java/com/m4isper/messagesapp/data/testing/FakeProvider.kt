package com.m4isper.messagesapp.data.testing

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import org.robolectric.shadows.ShadowContentResolver

/** Запись о вызове query к фейковому провайдеру. */
data class QueryCall(
    val uri: Uri,
    val projection: List<String>,
    val selection: String?,
    val selectionArgs: List<String>,
    val sortOrder: String?,
)

/** Запись о вызове insert/update/delete к фейковому провайдеру. */
data class WriteCall(
    val uri: Uri,
    val values: ContentValues?,
    val selection: String?,
    val selectionArgs: List<String>,
    val result: Int,
)

/**
 * Настраиваемый ContentProvider для Robolectric: тест задаёт обработчики
 * query/insert/update/delete и проверяет, что именно пришло в провайдер.
 */
class FakeProvider : ContentProvider() {
    var onQuery: (QueryCall) -> Cursor? = { null }
    var onInsert: (Uri, ContentValues?) -> Uri? = { _, _ -> null }
    var onUpdate: (WriteCall) -> Int = { 0 }
    var onDelete: (WriteCall) -> Int = { 0 }
    var onGetType: (Uri) -> String? = { null }

    val queries = mutableListOf<QueryCall>()
    val inserts = mutableListOf<WriteCall>()
    val updates = mutableListOf<WriteCall>()
    val deletes = mutableListOf<WriteCall>()

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ): Cursor? {
        val call =
            QueryCall(
                uri = uri,
                projection = projection.orEmpty().toList(),
                selection = selection,
                selectionArgs = selectionArgs.orEmpty().toList(),
                sortOrder = sortOrder,
            )
        queries += call
        return onQuery(call)
    }

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? {
        val result = onInsert(uri, values)
        inserts += WriteCall(uri, values, null, emptyList(), if (result != null) 1 else 0)
        return result
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<String>?,
    ): Int {
        val call = WriteCall(uri, values, selection, selectionArgs.orEmpty().toList(), 0)
        val result = onUpdate(call)
        updates += call.copy(result = result)
        return result
    }

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<String>?,
    ): Int {
        val call = WriteCall(uri, null, selection, selectionArgs.orEmpty().toList(), 0)
        val result = onDelete(call)
        deletes += call.copy(result = result)
        return result
    }

    override fun getType(uri: Uri): String? = onGetType(uri)
}

/** Регистрирует фейковый провайдер на authority системного URI (sms, mms, mms-sms, …). */
fun registerFakeProvider(
    vararg authorities: String,
    provider: FakeProvider = FakeProvider(),
): FakeProvider {
    authorities.forEach { authority -> ShadowContentResolver.registerProviderInternal(authority, provider) }
    return provider
}

/** Курсор из строк «колонка → значение»; колонки берутся из ключей строк. */
fun cursorOf(vararg rows: Map<String, Any?>): MatrixCursor {
    val columns = rows.flatMap { it.keys }.distinct()
    return cursorOf(columns, *rows)
}

/** Курсор с явными колонками: нужен, когда строка пустая или колонки важны по порядку. */
fun cursorOf(
    columns: List<String>,
    vararg rows: Map<String, Any?>,
): MatrixCursor =
    MatrixCursor(columns.toTypedArray()).apply {
        rows.forEach { row -> addRow(columns.map { column -> row[column] }.toTypedArray()) }
    }
