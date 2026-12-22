package com.m4isper.messagesapp.data.mms

import android.content.Intent
import com.m4isper.messagesapp.domain.model.MmsSendContract
import com.m4isper.messagesapp.domain.model.MmsSendRequest

/** Кладёт запрос отправки MMS в extras интента результата или будильника повтора. */
fun MmsSendRequest.putInto(intent: Intent) {
    intent.putExtra(MmsSendContract.EXTRA_REQUEST_ID, requestId)
    intent.putExtra(MmsSendContract.EXTRA_FILE_PATH, filePath)
    intent.putExtra(MmsSendContract.EXTRA_MMS_ROW_ID, mmsRowId)
    intent.putExtra(MmsSendContract.EXTRA_THREAD_ID, threadId)
    intent.putExtra(MmsSendContract.EXTRA_ADDRESS, address)
    if (subscriptionId != null) intent.putExtra(MmsSendContract.EXTRA_SUBSCRIPTION_ID, subscriptionId)
    intent.putExtra(MmsSendContract.EXTRA_ATTEMPTS, attempts)
}

/** Обратное чтение запроса; null — интент не относится к отправке MMS или повреждён. */
fun Intent.readMmsSendRequest(): MmsSendRequest? {
    val requestId = getStringExtra(MmsSendContract.EXTRA_REQUEST_ID)?.takeIf { it.isNotBlank() }
    val filePath = getStringExtra(MmsSendContract.EXTRA_FILE_PATH)?.takeIf { it.isNotBlank() }
    val address = getStringExtra(MmsSendContract.EXTRA_ADDRESS)?.takeIf { it.isNotBlank() }
    val rowId = getLongExtra(MmsSendContract.EXTRA_MMS_ROW_ID, INVALID_ID)
    val threadId = getLongExtra(MmsSendContract.EXTRA_THREAD_ID, INVALID_ID)
    val valid = requestId != null && filePath != null && address != null && rowId > 0 && threadId > 0
    if (!valid) return null
    val subscriptionId =
        if (hasExtra(MmsSendContract.EXTRA_SUBSCRIPTION_ID)) {
            getIntExtra(MmsSendContract.EXTRA_SUBSCRIPTION_ID, INVALID_SUBSCRIPTION).takeIf { it >= 0 }
        } else {
            null
        }
    val attempts = getIntExtra(MmsSendContract.EXTRA_ATTEMPTS, 1).coerceAtLeast(1)
    return MmsSendRequest(
        requestId = requireNotNull(requestId),
        filePath = requireNotNull(filePath),
        mmsRowId = rowId,
        threadId = threadId,
        address = requireNotNull(address),
        subscriptionId = subscriptionId,
        attempts = attempts,
    )
}

private const val INVALID_ID = -1L
private const val INVALID_SUBSCRIPTION = -1
