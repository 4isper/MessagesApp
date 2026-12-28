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

/** Вложение, подготовленное пользователем к отправке в исходящей MMS. */
data class MmsAttachmentDraft(
    val contentType: String,
    val fileName: String,
    val data: ByteArray,
    /** Длительность голосовой заметки в секундах; null — обычное вложение. */
    val durationSeconds: Int? = null,
) {
    val isImage: Boolean
        get() = contentType.startsWith("image/")
}

/** Исходящая MMS: получатели (один или группа), тема, текст и вложения. */
data class OutgoingMms(
    val addresses: List<String>,
    val body: String = "",
    val subject: String = "",
    val attachments: List<MmsAttachmentDraft> = emptyList(),
)

/** Итог загрузки выбранного пользователем файла во вложение MMS. */
sealed interface MmsAttachmentLoad {
    data class Loaded(
        val attachment: MmsAttachmentDraft,
    ) : MmsAttachmentLoad

    data object TooLarge : MmsAttachmentLoad

    data object Failed : MmsAttachmentLoad
}

/**
 * Отправка MMS, переживающая передачу через PendingIntent результата и будильник
 * повтора: запрос целиком лежит в extras, а PDU — во временном файле.
 */
data class MmsSendRequest(
    val requestId: String,
    val filePath: String,
    /** Строка `content://mms` в outbox, которую ведёт приложение до итога отправки. */
    val mmsRowId: Long,
    val threadId: Long,
    val address: String,
    val subscriptionId: Int?,
    /** Номер текущей попытки, начиная с 1. */
    val attempts: Int,
)

enum class MmsReportKind {
    DELIVERY,
    READ,
}

/** Отчёт о доставке или прочтении отправленной MMS из WAP-push (M-Delivery.ind / M-Read-Orig.ind). */
data class MmsReport(
    val kind: MmsReportKind,
    /** Message-ID отправленной MMS (колонка `m_id` строки провайдера). */
    val messageId: String,
    val address: String = "",
    val dateSeconds: Long = 0,
)

enum class MmsSendOutcome {
    SENT,
    RETRY,
    FAILED,
}

/** Константы обмена между data-слоем отправки MMS и приёмниками в app. */
object MmsSendContract {
    const val ACTION_RESULT = "com.m4isper.messagesapp.action.MMS_SEND_RESULT"
    const val ACTION_RETRY = "com.m4isper.messagesapp.action.MMS_SEND_RETRY"
    const val EXTRA_REQUEST_ID = "com.m4isper.messagesapp.extra.MMS_SEND_REQUEST_ID"
    const val EXTRA_FILE_PATH = "com.m4isper.messagesapp.extra.MMS_SEND_FILE"
    const val EXTRA_MMS_ROW_ID = "com.m4isper.messagesapp.extra.MMS_SEND_ROW_ID"
    const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.MMS_SEND_THREAD_ID"
    const val EXTRA_ADDRESS = "com.m4isper.messagesapp.extra.MMS_SEND_ADDRESS"
    const val EXTRA_SUBSCRIPTION_ID = "com.m4isper.messagesapp.extra.MMS_SEND_SUBSCRIPTION_ID"
    const val EXTRA_ATTEMPTS = "com.m4isper.messagesapp.extra.MMS_SEND_ATTEMPTS"

    /** Ключ, под которым системный MmsService кладёт uri сохранённой строки в fillIn. */
    const val EXTRA_SYSTEM_ROW_URI = "uri"

    /** Сколько раз всего пробуем отправить MMS при ответе MMS_ERROR_RETRY. */
    const val MAX_SEND_ATTEMPTS = 3
}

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
