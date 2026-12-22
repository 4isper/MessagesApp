package com.m4isper.messagesapp.data.mms

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import org.json.JSONObject

/** Ожидающий загрузки MMS запрос: уведомление, файл под PDU и число попыток. */
data class PendingMmsRequest(
    val id: String,
    val locationUrl: String,
    val transactionId: String,
    val from: String,
    val subject: String,
    val expiresAtMillis: Long?,
    val subscriptionId: Int?,
    val filePath: String,
    val attempts: Int,
)

/** Приватные SharedPreferences: незавершённые загрузки MMS переживают перезапуск. */
@Inject
@SingleIn(AppScope::class)
class SharedPrefsMmsRequestStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    internal fun get(id: String): PendingMmsRequest? = prefs.getString(key(id), null)?.let(::decode)

    internal fun put(request: PendingMmsRequest) {
        prefs.edit().putString(key(request.id), encode(request)).apply()
    }

    internal fun remove(id: String) {
        prefs.edit().remove(key(id)).apply()
    }

    /** Уже идущая загрузка того же уведомления (повторный WAP push от оператора). */
    internal fun findByLocation(locationUrl: String): PendingMmsRequest? =
        prefs.all.values
            .asSequence()
            .mapNotNull { value -> (value as? String)?.let(::decode) }
            .firstOrNull { request -> request.locationUrl == locationUrl }

    private fun key(id: String): String = KEY_PREFIX + id

    private fun encode(request: PendingMmsRequest): String =
        JSONObject()
            .put(FIELD_ID, request.id)
            .put(FIELD_LOCATION, request.locationUrl)
            .put(FIELD_TRANSACTION, request.transactionId)
            .put(FIELD_FROM, request.from)
            .put(FIELD_SUBJECT, request.subject)
            .put(FIELD_EXPIRES, request.expiresAtMillis ?: NO_VALUE)
            .put(FIELD_SUBSCRIPTION, request.subscriptionId ?: NO_VALUE)
            .put(FIELD_FILE, request.filePath)
            .put(FIELD_ATTEMPTS, request.attempts)
            .toString()

    private fun decode(raw: String): PendingMmsRequest? =
        runCatching {
            val json = JSONObject(raw)
            PendingMmsRequest(
                id = json.getString(FIELD_ID),
                locationUrl = json.getString(FIELD_LOCATION),
                transactionId = json.optString(FIELD_TRANSACTION),
                from = json.optString(FIELD_FROM),
                subject = json.optString(FIELD_SUBJECT),
                expiresAtMillis = json.optLong(FIELD_EXPIRES, NO_VALUE).takeIf { it != NO_VALUE },
                subscriptionId = json.optInt(FIELD_SUBSCRIPTION, NO_VALUE.toInt()).takeIf { it != NO_VALUE.toInt() },
                filePath = json.getString(FIELD_FILE),
                attempts = json.optInt(FIELD_ATTEMPTS, 1).coerceAtLeast(1),
            )
        }.getOrNull()

    private companion object {
        const val PREFS_NAME = "mms_requests"
        const val KEY_PREFIX = "request_"
        const val FIELD_ID = "id"
        const val FIELD_LOCATION = "location"
        const val FIELD_TRANSACTION = "transaction"
        const val FIELD_FROM = "from"
        const val FIELD_SUBJECT = "subject"
        const val FIELD_EXPIRES = "expires"
        const val FIELD_SUBSCRIPTION = "subscription"
        const val FIELD_FILE = "file"
        const val FIELD_ATTEMPTS = "attempts"
        const val NO_VALUE = -1L
    }
}
