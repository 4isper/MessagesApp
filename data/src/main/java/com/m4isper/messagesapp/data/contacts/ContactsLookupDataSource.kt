package com.m4isper.messagesapp.data.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.m4isper.messagesapp.domain.model.Participant
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.util.concurrent.ConcurrentHashMap

/**
 * Подставляет имя и фото из системной записной книжки по номеру телефона.
 * Контакты не копируются: без разрешения на контакты возвращается сам номер,
 * а положительный результат кэшируется на время жизни процесса.
 */
@Inject
@SingleIn(AppScope::class)
class ContactsLookupDataSource(
    private val context: Context,
) {
    private val cache = ConcurrentHashMap<String, Participant>()

    fun lookup(address: String): Participant {
        val number = address.trim()
        if (number.isEmpty()) return Participant(address = address)
        val cached = cache[number]
        val resolved =
            cached ?: if (hasContactsPermission()) {
                query(number)
            } else {
                Participant(address = number)
            }
        if (cached == null && resolved.contactId != null) cache[number] = resolved
        return resolved
    }

    private fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    private fun query(address: String): Participant {
        val uri =
            Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(address),
            )
        val projection =
            arrayOf(
                ContactsContract.PhoneLookup._ID,
                ContactsContract.PhoneLookup.DISPLAY_NAME,
                ContactsContract.PhoneLookup.PHOTO_URI,
            )
        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use Participant(address = address)
                Participant(
                    address = address,
                    contactId = cursor.getLong(0),
                    displayName = cursor.getString(1),
                    photoUri = cursor.getString(2),
                )
            } ?: Participant(address = address)
        }.getOrElse { Participant(address = address) }
    }
}
