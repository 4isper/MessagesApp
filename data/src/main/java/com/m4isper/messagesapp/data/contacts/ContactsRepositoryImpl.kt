package com.m4isper.messagesapp.data.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.m4isper.messagesapp.domain.model.PhoneContact
import com.m4isper.messagesapp.domain.repository.ContactsRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Контакты с номерами из системной записной книжки. Без READ_CONTACTS
 * возвращает пустой список; копии контактов не сохраняются.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ContactsRepositoryImpl(
    private val context: Context,
) : ContactsRepository {
    override suspend fun loadContacts(): List<PhoneContact> =
        withContext(Dispatchers.IO) {
            if (!hasPermission()) return@withContext emptyList()
            try {
                queryContacts()
            } catch (e: SecurityException) {
                Log.w(TAG, "Contacts query requires READ_CONTACTS", e)
                emptyList()
            }
        }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    private fun queryContacts(): List<PhoneContact> {
        val projection =
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
            )
        val rows = mutableListOf<PhoneContact>()
        context.contentResolver
            .query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val number = cursor.getString(NUMBER_COLUMN).orEmpty().trim()
                    if (number.isEmpty()) continue
                    rows +=
                        PhoneContact(
                            contactId = cursor.getLong(CONTACT_ID_COLUMN),
                            displayName = cursor.getString(NAME_COLUMN).orEmpty().trim(),
                            phoneNumber = number,
                            photoUri = cursor.getString(PHOTO_COLUMN)?.takeIf { it.isNotBlank() },
                        )
                }
            }
        return rows
            .distinctBy { contact -> contact.contactId to contact.phoneNumber.filter(Char::isDigit) }
            .sortedWith { first, second -> first.label.compareTo(second.label, ignoreCase = true) }
    }

    private companion object {
        const val TAG = "ContactsRepositoryImpl"
        const val CONTACT_ID_COLUMN = 0
        const val NAME_COLUMN = 1
        const val NUMBER_COLUMN = 2
        const val PHOTO_COLUMN = 3
    }
}
