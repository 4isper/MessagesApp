package com.m4isper.messagesapp.domain.model

/** Сколько места на устройстве занимают сообщения и вложения MMS. */
data class StorageUsage(
    val smsCount: Int = 0,
    val mmsCount: Int = 0,
    val attachmentCount: Int = 0,
    val attachmentBytes: Long = 0L,
    /** Фото MMS (части с типом image/…): их можно пережать в JPEG. */
    val photoCount: Int = 0,
    val photoBytes: Long = 0L,
    val threads: List<ThreadStorage> = emptyList(),
) {
    val messageCount: Int
        get() = smsCount + mmsCount
}

/** Итог пакетного пережатия фото MMS: сколько сжато, сколько места освобождено и сколько не удалось. */
data class PhotoCompressionResult(
    val compressed: Int = 0,
    val savedBytes: Long = 0L,
    val failed: Int = 0,
)

/** Разбивка хранилища по одной ветке переписки. */
data class ThreadStorage(
    val threadId: Long,
    val smsCount: Int = 0,
    val mmsCount: Int = 0,
    val attachmentCount: Int = 0,
    val attachmentBytes: Long = 0L,
    val photoCount: Int = 0,
    val photoBytes: Long = 0L,
) {
    val messageCount: Int
        get() = smsCount + mmsCount
}
