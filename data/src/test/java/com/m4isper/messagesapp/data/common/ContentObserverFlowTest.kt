package com.m4isper.messagesapp.data.common

import android.content.ContentResolver
import android.os.Looper
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.data.testing.awaitTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class ContentObserverFlowTest {
    private val context = RuntimeEnvironment.getApplication()
    private val resolver: ContentResolver = context.contentResolver

    @Test
    fun `flow emits immediately and unregisters observers on cancel`() =
        runBlocking {
            val emissions = AtomicInteger(0)
            val job =
                launch(Dispatchers.IO) {
                    resolver.observeUris(SmsUris.SMS, SmsUris.MMS).collect { emissions.incrementAndGet() }
                }
            awaitTrue { emissions.get() == 1 }
            assertTrue(shadowOf(resolver).getContentObservers(SmsUris.SMS).isNotEmpty())
            assertTrue(shadowOf(resolver).getContentObservers(SmsUris.MMS).isNotEmpty())

            job.cancelAndJoin()

            assertTrue(shadowOf(resolver).getContentObservers(SmsUris.SMS).isEmpty())
            assertTrue(shadowOf(resolver).getContentObservers(SmsUris.MMS).isEmpty())
        }

    @Test
    fun `flow emits again when a watched uri changes`() =
        runBlocking {
            val emissions = AtomicInteger(0)
            val job =
                launch(Dispatchers.IO) {
                    resolver.observeUris(SmsUris.SMS).collect { emissions.incrementAndGet() }
                }
            awaitTrue { emissions.get() == 1 }

            resolver.notifyChange(SmsUris.SMS, null)
            shadowOf(Looper.getMainLooper()).idle()

            awaitTrue { emissions.get() >= 2 }
            assertEquals(2, emissions.get())
            job.cancelAndJoin()
        }
}
