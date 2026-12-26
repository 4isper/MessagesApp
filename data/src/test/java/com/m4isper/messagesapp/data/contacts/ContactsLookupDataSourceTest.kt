package com.m4isper.messagesapp.data.contacts

import android.Manifest
import android.os.Looper
import android.provider.ContactsContract
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ContactsLookupDataSourceTest {
    private val application = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("com.android.contacts")
    private val contacts = ContactsLookupDataSource(application)

    @Test
    fun `contact is resolved and cached when permission is granted`() {
        shadowOf(application).grantPermissions(Manifest.permission.READ_CONTACTS)
        provider.onQuery = { call ->
            if (call.uri.toString().contains("79990001122")) {
                cursorOf(
                    mapOf(
                        "_id" to 5L,
                        "display_name" to "Иван",
                        "photo_uri" to "content://photo/5",
                    ),
                )
            } else {
                cursorOf()
            }
        }

        val first = contacts.lookup(" +79990001122 ")

        assertEquals(
            Participant(
                address = "+79990001122",
                contactId = 5L,
                displayName = "Иван",
                photoUri = "content://photo/5",
            ),
            first,
        )
        assertEquals(first, contacts.lookup("+79990001122"))
        assertEquals(1, provider.queries.size)
        assertTrue(
            provider.queries
                .single()
                .uri
                .toString()
                .startsWith("content://com.android.contacts/phone_lookup"),
        )
    }

    @Test
    fun `without permission lookup does not query contacts`() {
        val participant = contacts.lookup(" +79990001122 ")

        assertEquals(Participant(address = "+79990001122"), participant)
        assertTrue(provider.queries.isEmpty())
    }

    @Test
    fun `unknown number stays the number and is cached until contacts change`() {
        shadowOf(application).grantPermissions(Manifest.permission.READ_CONTACTS)
        provider.onQuery = { cursorOf() }

        assertEquals(Participant(address = "+79990001122"), contacts.lookup("+79990001122"))
        assertEquals(Participant(address = "+79990001122"), contacts.lookup("+79990001122"))
        assertEquals(1, provider.queries.size)

        application.contentResolver.notifyChange(ContactsContract.Contacts.CONTENT_URI, null)
        shadowOf(Looper.getMainLooper()).idle()

        contacts.lookup("+79990001122")
        assertEquals(2, provider.queries.size)
    }

    @Test
    fun `contacts failure falls back to the number`() {
        shadowOf(application).grantPermissions(Manifest.permission.READ_CONTACTS)
        provider.onQuery = { throw SecurityException("denied") }

        assertEquals(Participant(address = "+79990001122"), contacts.lookup("+79990001122"))

        provider.onQuery = { null }
        assertEquals(Participant(address = "+79990002233"), contacts.lookup("+79990002233"))
    }

    @Test
    fun `blank address returns without querying`() {
        shadowOf(application).grantPermissions(Manifest.permission.READ_CONTACTS)

        assertEquals(Participant(address = ""), contacts.lookup(""))
        assertEquals(Participant(address = "   "), contacts.lookup("   "))
        assertTrue(provider.queries.isEmpty())
    }
}
