package com.m4isper.messagesapp.data.mms

import android.content.Context
import android.provider.Telephony
import android.util.Log

/** Находит строку отправленной MMS по Message-ID из отчёта (колонка `m_id`). */
internal class MmsReportResolver(
    private val context: Context,
) {
    fun findMmsId(messageId: String): Long? {
        val trimmed = messageId.trim()
        if (trimmed.isEmpty()) return null
        val bare = trimmed.removeSurrounding("<", ">")
        val candidates = listOf(trimmed, bare, "<$bare>").filter { it.isNotEmpty() }.distinct()
        val selection = candidates.joinToString(" OR ") { "$MESSAGE_ID_COLUMN = ?" }
        val outcome =
            runCatching {
                context.contentResolver
                    .query(
                        Telephony.Mms.CONTENT_URI,
                        arrayOf(ID_COLUMN),
                        selection,
                        candidates.toTypedArray(),
                        "$ID_COLUMN DESC",
                    )?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
            }
        outcome.onFailure { error -> Log.w(TAG, "Unable to resolve MMS by message id", error) }
        return outcome.getOrNull()
    }

    private companion object {
        const val TAG = "MmsReportResolver"
        const val ID_COLUMN = "_id"
        const val MESSAGE_ID_COLUMN = "m_id"
    }
}
