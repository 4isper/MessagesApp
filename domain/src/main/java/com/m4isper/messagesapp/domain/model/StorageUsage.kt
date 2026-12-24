package com.m4isper.messagesapp.domain.model

/** Сколько места на устройстве занимают сообщения и вложения MMS. */
data class StorageUsage(
    val smsCount: Int = 0,
    val mmsCount: Int = 0,
    val attachmentCount: Int = 0,
    val attachmentBytes: Long = 0L,
    val threads: List<ThreadStorage> = emptyList(),
) {
    val messageCount: Int
        get() = smsCount + mmsCount
}

/** Разбивка хранилища по одной ветке переписки. */
data class ThreadStorage(
    val threadId: Long,
    val smsCount: Int = 0,
    val mmsCount: Int = 0,
    val attachmentCount: Int = 0,
    val attachmentBytes: Long = 0L,
) {
    val messageCount: Int
        get() = smsCount + mmsCount
}
