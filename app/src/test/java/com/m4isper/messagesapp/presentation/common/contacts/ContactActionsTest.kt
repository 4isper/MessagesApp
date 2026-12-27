package com.m4isper.messagesapp.presentation.common.contacts

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.provider.ContactsContract
import com.m4isper.messagesapp.domain.model.VCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Действия над контактами адресуются «Контактам» (com.m4isper.contactsapp), когда те
 * установлены и обрабатывают intent, и падают обратно на системный выбор, когда нет.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ContactActionsTest {
    private val application = RuntimeEnvironment.getApplication()
    private val packageManager get() = application.packageManager
    private lateinit var activity: Activity

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        // Сверяем выбор адресата, а не резолвер Robolectric: без него startActivity
        // не должен падать на неподходящем пакете.
        shadowOf(application).checkActivities(false)
    }

    @Test
    fun `open contact without the contacts app falls back to the system`() {
        val started = start { openContact(activity, 5L) }

        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(Uri.parse("content://com.android.contacts/contacts/5"), started.data)
        assertNull(started.`package`)
    }

    @Test
    fun `open contact goes to the contacts app when it handles the intent`() {
        registerContactsHandler(Intent(Intent.ACTION_VIEW, CONTACT_URI))

        val started = start { openContact(activity, 5L) }

        assertEquals(CONTACTS_APP_PACKAGE, started.`package`)
        assertEquals(Intent.ACTION_VIEW, started.action)
    }

    @Test
    fun `add contact without the contacts app keeps the phone extra for the system`() {
        val started = start { addContact(activity, PHONE) }

        assertNull(started.`package`)
        assertEquals(Intent.ACTION_INSERT, started.action)
        assertEquals(PHONE, started.getStringExtra(ContactsContract.Intents.Insert.PHONE))
    }

    @Test
    fun `add contact goes to the contacts app with the phone extra`() {
        registerContactsHandler(Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI))

        val started = start { addContact(activity, PHONE) }

        assertEquals(CONTACTS_APP_PACKAGE, started.`package`)
        assertEquals(PHONE, started.getStringExtra(ContactsContract.Intents.Insert.PHONE))
    }

    @Test
    fun `pick contact without the contacts app uses the system phone picker`() {
        val intent = pickContactIntent(activity)

        assertNull(intent.`package`)
        assertEquals(Intent.ACTION_PICK, intent.action)
        assertEquals(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, intent.data)
    }

    @Test
    fun `pick contact goes to the contacts app when it handles the phone pick`() {
        registerContactsHandler(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))

        val intent = pickContactIntent(activity)

        assertEquals(CONTACTS_APP_PACKAGE, intent.`package`)
        assertEquals(Intent.ACTION_PICK, intent.action)
        assertEquals(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, intent.data)
    }

    @Test
    fun `dial opens the dialer without a package`() {
        val started = start { dialNumber(activity, PHONE) }

        assertEquals(Intent.ACTION_DIAL, started.action)
        assertEquals(Uri.fromParts("tel", PHONE, null), started.data)
        assertNull(started.`package`)
    }

    @Test
    fun `vcard without the contacts app opens by the system with the vcard mime type`() {
        val started = start { openVCard(activity, V_CARD_URI) }

        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(VCard.MIME_TYPE, started.type)
        assertEquals(V_CARD_URI, started.data)
        assertNull(started.`package`)
        assertTrue(started.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(V_CARD_URI, started.clipData?.getItemAt(0)?.uri)
    }

    @Test
    fun `vcard goes to the contacts app for the import preview`() {
        registerContactsHandler(Intent(Intent.ACTION_VIEW).setDataAndType(V_CARD_URI, VCard.MIME_TYPE))

        val started = start { openVCard(activity, V_CARD_URI) }

        assertEquals(CONTACTS_APP_PACKAGE, started.`package`)
        assertEquals(VCard.MIME_TYPE, started.type)
        assertEquals(V_CARD_URI, started.data)
    }

    private fun start(action: () -> Boolean): Intent {
        assertTrue(action())
        return shadowOf(activity).nextStartedActivity
    }

    // В Robolectric 4.18 addResolveInfoForIntent помечен deprecated, но замены с той же
    // семантикой (точный ответ resolveActivity на explicit-intent) в API нет.
    @Suppress("DEPRECATION")
    private fun registerContactsHandler(intent: Intent) {
        shadowOf(packageManager).installPackage(PackageInfo().apply { packageName = CONTACTS_APP_PACKAGE })
        intent.setPackage(CONTACTS_APP_PACKAGE)
        val info =
            ActivityInfo().apply {
                packageName = CONTACTS_APP_PACKAGE
                name = "$CONTACTS_APP_PACKAGE.MainActivity"
                exported = true
            }
        shadowOf(packageManager).addResolveInfoForIntent(intent, ResolveInfo().apply { activityInfo = info })
    }

    private companion object {
        const val PHONE = "+79990001122"

        val CONTACT_URI: Uri = Uri.parse("content://com.android.contacts/contacts/5")
        val V_CARD_URI: Uri = Uri.parse("content://com.m4isper.messagesapp.mmsfiles/mms_shared/vcard_77.vcf")
    }
}
