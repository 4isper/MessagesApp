package com.m4isper.messagesapp.data.contacts

import android.Manifest
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.PhoneContact
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ContactsRepositoryImplTest {
    private val application = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("com.android.contacts")
    private val repository = ContactsRepositoryImpl(application)

    @Test
    fun `contacts are read sorted by name and blank numbers are skipped`() =
        runTest {
            shadowOf(application).grantPermissions(Manifest.permission.READ_CONTACTS)
            provider.onQuery = {
                cursorOf(
                    mapOf(
                        "contact_id" to 2L,
                        "display_name" to "Борис",
                        "data1" to "+79990002233",
                        "photo_uri" to null,
                    ),
                    mapOf(
                        "contact_id" to 1L,
                        "display_name" to "Анна",
                        "data1" to "+79990001122",
                        "photo_uri" to "content://photo/1",
                    ),
                    mapOf(
                        "contact_id" to 3L,
                        "display_name" to "Пустой",
                        "data1" to "   ",
                        "photo_uri" to null,
                    ),
                )
            }

            val contacts = repository.loadContacts()

            assertEquals(
                listOf(
                    PhoneContact(1L, "Анна", "+79990001122", "content://photo/1"),
                    PhoneContact(2L, "Борис", "+79990002233"),
                ),
                contacts,
            )
            assertTrue(
                provider.queries
                    .single()
                    .uri
                    .toString()
                    .startsWith("content://com.android.contacts/data/phones"),
            )
        }

    @Test
    fun `duplicate numbers of one contact are returned once`() =
        runTest {
            shadowOf(application).grantPermissions(Manifest.permission.READ_CONTACTS)
            provider.onQuery = {
                cursorOf(
                    mapOf(
                        "contact_id" to 1L,
                        "display_name" to "Анна",
                        "data1" to "+7 999 000-11-22",
                        "photo_uri" to null,
                    ),
                    mapOf("contact_id" to 1L, "display_name" to "Анна", "data1" to "+79990001122", "photo_uri" to null),
                )
            }

            val contacts = repository.loadContacts()

            assertEquals(listOf(PhoneContact(1L, "Анна", "+7 999 000-11-22")), contacts)
        }

    @Test
    fun `without contacts permission the list is empty and provider is not queried`() =
        runTest {
            provider.onQuery = { error("provider must not be queried") }

            assertTrue(repository.loadContacts().isEmpty())
            assertTrue(provider.queries.isEmpty())
        }

    @Test
    fun `provider failure returns empty list`() =
        runTest {
            shadowOf(application).grantPermissions(Manifest.permission.READ_CONTACTS)
            provider.onQuery = { throw SecurityException("denied") }

            assertTrue(repository.loadContacts().isEmpty())
        }
}
