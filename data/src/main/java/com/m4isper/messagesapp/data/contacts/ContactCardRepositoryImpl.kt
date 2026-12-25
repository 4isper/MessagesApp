package com.m4isper.messagesapp.data.contacts

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.m4isper.messagesapp.domain.model.ContactCard
import com.m4isper.messagesapp.domain.model.ContactPhone
import com.m4isper.messagesapp.domain.repository.ContactCardRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Читает карточку контакта из системного провайдера по URI, который вернул
 * системный выбор телефона: имя, структурное имя, телефоны с типами, почту,
 * организацию и заметку. Копии контакта в приложении не остаются.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ContactCardRepositoryImpl(
    private val context: Context,
) : ContactCardRepository {
    override suspend fun load(contactUri: String): ContactCard? =
        withContext(Dispatchers.IO) {
            if (!hasPermission()) return@withContext null
            val contactId = contactIdOf(contactUri) ?: return@withContext null
            try {
                readCard(contactId)
            } catch (e: SecurityException) {
                Log.w(TAG, "Contact card query requires READ_CONTACTS", e)
                null
            }
        }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /** Системный выбор возвращает строку Data; запасной вариант — URI самого контакта. */
    private fun contactIdOf(contactUri: String): Long? {
        val uri = runCatching { Uri.parse(contactUri) }.getOrNull() ?: return null
        val fromRow =
            runCatching {
                context.contentResolver
                    .query(uri, arrayOf(ContactsContract.Data.CONTACT_ID), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0).takeIf { it > 0 } else null }
            }.getOrNull()
        if (fromRow != null) return fromRow
        return runCatching { ContentUris.parseId(uri).takeIf { it > 0 } }.getOrNull()
    }

    private fun readCard(contactId: Long): ContactCard? {
        val displayName = loadDisplayName(contactId)
        val card = CardBuilder()
        val projection =
            arrayOf(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.Data.DATA1,
                ContactsContract.Data.DATA2,
                ContactsContract.Data.DATA3,
            )
        context.contentResolver
            .query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                "${ContactsContract.Data.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null,
            )?.use { cursor ->
                val mimeIndex = cursor.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE)
                val data1 = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA1)
                val data2 = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA2)
                val data3 = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA3)
                while (cursor.moveToNext()) {
                    val type = cursor.getString(mimeIndex).orEmpty()
                    val first = cursor.getString(data1).orEmpty()
                    val second = cursor.getString(data2).orEmpty()
                    val third = cursor.getString(data3).orEmpty()
                    card.addRow(type, first, second, third)
                }
            }
        return card.toCard(displayName)
    }

    private fun loadDisplayName(contactId: Long): String =
        context.contentResolver
            .query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts.DISPLAY_NAME),
                "${ContactsContract.Contacts._ID} = ?",
                arrayOf(contactId.toString()),
                null,
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else "" }
            .orEmpty()

    private companion object {
        const val TAG = "ContactCardRepository"
    }
}

/** Накопитель строк Data для одного контакта: разные MIME-типы складываются в поля карточки. */
private class CardBuilder {
    private var givenName = ""
    private var familyName = ""
    private var organization = ""
    private var note = ""
    private val phones = mutableListOf<ContactPhone>()
    private val emails = mutableListOf<String>()

    fun addRow(
        mimeType: String,
        first: String,
        second: String,
        third: String,
    ) {
        when (mimeType) {
            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                givenName = second.trim()
                familyName = third.trim()
            }
            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                val number = first.trim()
                if (number.isNotEmpty()) {
                    phones += ContactPhone(number, phoneType(second.trim().toIntOrNull()))
                }
            }
            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                val email = first.trim()
                if (email.isNotEmpty()) emails += email
            }
            ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                if (organization.isEmpty()) organization = first.trim()
            }
            ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                if (first.isNotBlank()) note = first.trim()
            }
        }
    }

    fun toCard(displayName: String): ContactCard? {
        val name = displayName.trim()
        if (name.isEmpty() && phones.isEmpty()) return null
        return ContactCard(
            displayName = name,
            givenName = givenName,
            familyName = familyName,
            phones = phones.distinctBy { phone -> phone.number },
            emails = emails.distinct(),
            organization = organization,
            note = note,
        )
    }

    private fun phoneType(raw: Int?): String =
        when (raw) {
            ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> "CELL"
            ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "HOME"
            ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "WORK"
            ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK,
            ContactsContract.CommonDataKinds.Phone.TYPE_FAX_HOME,
            -> "FAX"
            ContactsContract.CommonDataKinds.Phone.TYPE_PAGER -> "PAGER"
            else -> ""
        }
}
