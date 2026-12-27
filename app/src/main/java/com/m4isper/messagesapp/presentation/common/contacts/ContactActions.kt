package com.m4isper.messagesapp.presentation.common.contacts

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import com.m4isper.messagesapp.domain.model.VCard

/** Пакет «Контактов»: действия над контактами адресуются ему, если он обрабатывает intent. */
const val CONTACTS_APP_PACKAGE = "com.m4isper.contactsapp"

/** Открыть диалер с подставленным номером — звонок без разрешения CALL_PHONE. */
fun dialNumber(
    context: Context,
    address: String,
): Boolean = startSafely(context, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", address, null)))

/** Открыть карточку контакта: в «Контактах», если установлены, иначе — системным выбором. */
fun openContact(
    context: Context,
    contactId: Long,
): Boolean {
    val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
    return startContactAction(context, Intent(Intent.ACTION_VIEW, uri))
}

/** Создать контакт с уже подставленным номером (в «Контактах», если установлены). */
fun addContact(
    context: Context,
    address: String,
): Boolean {
    val intent =
        Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
            .putExtra(ContactsContract.Intents.Insert.PHONE, address)
    return startContactAction(context, intent)
}

/**
 * Открыть `.vcf` в «Контактах» (там предпросмотр импорта) или системным обработчиком.
 * Тип нормализуем в `text/x-vcard`: по нему «Контакты» узнают карточку, даже если
 * часть пришла как `text/directory` или `application/octet-stream`.
 */
fun openVCard(
    context: Context,
    vCardUri: Uri,
): Boolean {
    val intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(vCardUri, VCard.MIME_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .apply { clipData = ClipData.newRawUri(null, vCardUri) }
    return startContactAction(context, intent)
}

/**
 * Выбор телефона контакта для вложения: сначала «Контакты» (отдают строку Data
 * или lookup-URI), без них — системный выбор телефона.
 */
fun pickContactIntent(context: Context): Intent {
    val implicit = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
    return contactsAppIntent(context, implicit) ?: implicit
}

private fun startContactAction(
    context: Context,
    intent: Intent,
): Boolean = startSafely(context, contactsAppIntent(context, intent) ?: intent)

/** Явный intent в пакет «Контактов», если там есть обработчик; иначе null — звать систему. */
private fun contactsAppIntent(
    context: Context,
    intent: Intent,
): Intent? {
    val explicit = Intent(intent).setPackage(CONTACTS_APP_PACKAGE)
    val resolved = context.packageManager.resolveActivity(explicit, PackageManager.MATCH_DEFAULT_ONLY)
    return explicit.takeIf { resolved != null }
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
