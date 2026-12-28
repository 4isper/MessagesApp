package com.m4isper.messagesapp.data.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.m4isper.messagesapp.domain.model.Participant
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Подставляет имя и фото из системной записной книжки по номеру телефона.
 * Контакты не копируются: без разрешения на контакты возвращается сам номер.
 * Результат кэшируется на время жизни процесса, включая «номер не найден»:
 * иначе каждый участник без контакта заново ходил бы в PhoneLookup на каждую
 * перезагрузку списка чатов и каждое сообщение. Кэш сбрасывается при изменении
 * записной книжки.
 */
@Inject
@SingleIn(AppScope::class)
class ContactsLookupDataSource(
    private val context: Context,
) {
    private val cache =
        object : LinkedHashMap<String, Participant>(INITIAL_CACHE_CAPACITY, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Participant>?): Boolean =
                size > MAX_CACHE_ENTRIES
        }
    private val contactsObserver =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                synchronized(cache) { cache.clear() }
            }
        }

    @Volatile
    private var observerRegistered = false

    fun lookup(address: String): Participant {
        val number = address.trim()
        if (number.isEmpty()) return Participant(address = address)
        return synchronized(cache) { cache[number] } ?: resolveAndCache(number)
    }

    private fun resolveAndCache(number: String): Participant {
        // Без разрешения не кэшируем: выдача могла быть позже, а запрос не делался.
        if (!hasContactsPermission()) return Participant(address = number)
        ensureObserver()
        val resolved = query(number)
        synchronized(cache) { cache[number] = resolved }
        return resolved
    }

    /**
     * Наблюдатель за контактами регистрируется лениво и только с разрешением:
     * `registerContentObserver` на contacts-URI без READ_CONTACTS бросает SecurityException,
     * а приложение должно открываться до выдачи разрешений.
     */
    private fun ensureObserver() {
        if (observerRegistered) return
        synchronized(this) {
            if (observerRegistered) return
            try {
                context.contentResolver.registerContentObserver(
                    ContactsContract.Contacts.CONTENT_URI,
                    true,
                    contactsObserver,
                )
                observerRegistered = true
            } catch (expected: SecurityException) {
                Log.w(TAG, "Contacts observer is not allowed yet", expected)
            }
        }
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

    private companion object {
        const val INITIAL_CACHE_CAPACITY = 64
        const val LOAD_FACTOR = 0.75f
        const val MAX_CACHE_ENTRIES = 4096
        const val TAG = "ContactsLookupDataSource"
    }
}
