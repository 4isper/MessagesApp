package com.m4isper.messagesapp.domain.model

/** WAP-push уведомление о входящей MMS (M-Notification.ind). */
data class MmsNotification(
    /** Адрес, с которого системный MmsService скачает PDU. */
    val locationUrl: String,
    /** Идентификатор транзакции (hex) — для журналирования и сопоставления. */
    val transactionId: String = "",
    val from: String = "",
    val subject: String = "",
    val messageClass: String = "",
    val messageSizeBytes: Long = 0,
    /** Момент истечения на MMSC, epoch millis; null — не указан. */
    val expiresAtMillis: Long? = null,
    val subscriptionId: Int? = null,
)

/**
 * Часть загруженной MMS: декодированный текст (для текстовых частей) или
 * бинарные данные вложения. SMIL тоже приходит текстом и сохраняется в провайдер.
 */
data class MmsPartData(
    val contentType: String,
    val fileName: String = "",
    val contentId: String = "",
    val contentLocation: String = "",
    val text: String? = null,
    val data: ByteArray? = null,
)

/** Разобранная загруженная MMS (M-Retrieve.conf). */
data class RetrievedMms(
    val from: String,
    val to: List<String> = emptyList(),
    val cc: List<String> = emptyList(),
    val subject: String = "",
    /** Время сообщения из заголовка Date, секунды epoch; 0 — не указано. */
    val dateSeconds: Long = 0,
    val messageId: String = "",
    val transactionId: String = "",
    val contentType: String = "",
    val messageClass: String = "",
    val parts: List<MmsPartData> = emptyList(),
)

/** Результат сохранения входящей MMS в системный Telephony-провайдер. */
data class DownloadedMms(
    val mmsId: Long,
    val threadId: Long,
    val sender: String,
    val subject: String,
    /** Текст MMS (текстовые части) — для проверки стоп-слов и превью уведомления. */
    val body: String,
    val subscriptionId: Int? = null,
)

/** Константы обмена между data-слоем загрузки и приёмником результата в app. */
object MmsDownloadContract {
    const val ACTION_RESULT = "com.m4isper.messagesapp.action.MMS_DOWNLOAD_RESULT"
    const val ACTION_RETRY = "com.m4isper.messagesapp.action.MMS_DOWNLOAD_RETRY"
    const val EXTRA_REQUEST_ID = "com.m4isper.messagesapp.extra.MMS_REQUEST_ID"

    /** Сколько раз всего пробуем скачать MMS при ответе MMS_ERROR_RETRY. */
    const val MAX_DOWNLOAD_ATTEMPTS = 3
}
