package com.m4isper.messagesapp.testing

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import java.util.concurrent.CopyOnWriteArrayList

private val SMS_URI: Uri = Uri.parse("content://sms")

/**
 * Провайдер SMS в памяти для Robolectric-тестов приёмников: хранит строки по id,
 * при insert назначает id и ветку по адресу, отвечает на чтение строки, ветки и
 * обновление статуса. Возвращает null на запросы, которых тест не ждёт.
 */
class FakeSmsProvider : ContentProvider() {
    private val rows = linkedMapOf<Long, ContentValues>()
    private val threads = mutableMapOf<String, Long>()
    private var nextId = 100L
    private var nextThreadId = 1_000L
    val inserts = CopyOnWriteArrayList<ContentValues>()
    val updates = CopyOnWriteArrayList<Pair<Long, ContentValues>>()

    /** Закрепляет ветку за адресом: входящие и ответы попадут в один диалог. */
    @Synchronized
    fun threadFor(
        address: String,
        threadId: Long,
    ) {
        threads[address] = threadId
    }

    /** Кладёт готовую строку (например, упавшее исходящее) и возвращает её id. */
    @Synchronized
    fun seed(values: ContentValues): Long {
        val id = nextId++
        val copy = ContentValues(values)
        copy.put("_id", id)
        rows[id] = copy
        return id
    }

    @Synchronized
    fun row(id: Long): ContentValues? = rows[id]

    fun insertsWithBody(body: String): List<ContentValues> =
        inserts.filter { values -> values.getAsString("body") == body }

    override fun onCreate(): Boolean = true

    @Synchronized
    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri {
        val id = nextId++
        val copy = ContentValues(values ?: ContentValues())
        val address = copy.getAsString("address").orEmpty()
        val threadId = if (copy.containsKey("thread_id")) copy.getAsLong("thread_id") else null
        if (threadId == null || threadId <= 0) {
            copy.put("thread_id", threads.getOrPut(address) { nextThreadId++ })
        }
        copy.put("_id", id)
        rows[id] = copy
        inserts += ContentValues(copy)
        return ContentUris.withAppendedId(SMS_URI, id)
    }

    @Synchronized
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val id = uri.lastPathSegment?.toLongOrNull()
        val columns = projection ?: arrayOf("_id")
        val matched =
            when {
                id != null -> rows[id]?.let { row -> listOf(id to row) }
                selection?.contains("thread_id") == true && !selectionArgs.isNullOrEmpty() -> {
                    val threadId = selectionArgs[0]
                    rows.entries
                        .filter { (_, values) -> values.getAsString("thread_id") == threadId }
                        .map { it.key to it.value }
                }
                selection?.contains("read") == true -> emptyList()
                else -> null
            }
        return matched?.let { pairs -> cursorOf(columns, pairs) }
    }

    @Synchronized
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        val id = uri.lastPathSegment?.toLongOrNull()
        val row = id?.let(rows::get)
        return if (id == null || row == null) {
            0
        } else {
            val copy = ContentValues(values ?: ContentValues())
            updates += id to ContentValues(copy)
            row.putAll(copy)
            1
        }
    }

    @Synchronized
    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        val id = uri.lastPathSegment?.toLongOrNull()
        return if (id != null && rows.remove(id) != null) 1 else 0
    }

    override fun getType(uri: Uri): String? = null

    private fun cursorOf(
        columns: Array<out String>,
        rows: List<Pair<Long, ContentValues>>,
    ): Cursor {
        val cursor = MatrixCursor(columns)
        rows.forEach { (id, values) ->
            cursor.addRow(columns.map { column -> if (column == "_id") id else values.get(column) })
        }
        return cursor
    }
}

/** Пустой MMS-провайдер для тестов, где читается только SMS-таблица. */
class EmptyMmsProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    @Synchronized
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor = MatrixCursor(projection ?: arrayOf("_id"))

    override fun getType(uri: Uri): String? = null

    @Synchronized
    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    @Synchronized
    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    @Synchronized
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
