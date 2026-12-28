package com.m4isper.messagesapp.data.sms

import android.content.ContentResolver
import android.net.Uri
import android.util.Log

/**
 * Отправитель входящей MMS (FROM = 137) или получатель исходящей (TO = 151)
 * из таблицы `content://mms/<id>/addr`; пустая строка, если адресов нет.
 */
internal fun readMmsAddress(
    resolver: ContentResolver,
    mmsId: Long,
    box: Int,
): String {
    val preferredType = if (box == SmsColumns.MMS_BOX_INBOX) MMS_ADDR_FROM else MMS_ADDR_TO
    val addresses = mutableListOf<Pair<Int, String>>()
    val cursor =
        runCatching {
            resolver.query(
                Uri.parse("content://mms/$mmsId/addr"),
                arrayOf(MMS_ADDR_ADDRESS, MMS_ADDR_TYPE),
                null,
                null,
                null,
            )
        }.onFailure { error -> Log.w(TAG, "MMS addresses are unavailable for message $mmsId", error) }.getOrNull()
    cursor?.use { c ->
        while (c.moveToNext()) {
            val address = c.getString(0).orEmpty().trim()
            if (address.isNotEmpty()) addresses += c.getInt(1) to address
        }
    }
    return addresses.firstOrNull { (type, _) -> type == preferredType }?.second
        ?: addresses.firstOrNull()?.second.orEmpty()
}

private const val TAG = "MmsAddressReader"
private const val MMS_ADDR_ADDRESS = "address"
private const val MMS_ADDR_TYPE = "type"
private const val MMS_ADDR_FROM = 137
private const val MMS_ADDR_TO = 151
