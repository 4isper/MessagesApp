package com.m4isper.messagesapp.presentation.common.contacts

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log

/** Открыть диалер с подставленным номером — звонок без разрешения CALL_PHONE. */
fun dialNumber(
    context: Context,
    address: String,
): Boolean = startSafely(context, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", address, null)))

/** Открыть карточку контакта из системной записной книжки. */
fun openContact(
    context: Context,
    contactId: Long,
): Boolean {
    val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
    return startSafely(context, Intent(Intent.ACTION_VIEW, uri))
}

/** Создать контакт с уже подставленным номером. */
fun addContact(
    context: Context,
    address: String,
): Boolean {
    val intent =
        Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
            .putExtra(ContactsContract.Intents.Insert.PHONE, address)
    return startSafely(context, intent)
}

private fun startSafely(
    context: Context,
    intent: Intent,
): Boolean =
    try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "No activity to handle ${intent.action}", e)
        false
    }

private const val TAG = "ContactActions"
