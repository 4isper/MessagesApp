package com.m4isper.messagesapp.data.draft

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsDraftStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `draft survives a new store instance`() =
        runBlocking {
            SharedPrefsDraftStore(context).save("thread:1", "Привет")
            assertEquals("Привет", SharedPrefsDraftStore(context).load("thread:1"))
        }

    @Test
    fun `missing draft reads as empty text`() =
        runBlocking {
            assertEquals("", SharedPrefsDraftStore(context).load("thread:404"))
        }

    @Test
    fun `clear removes only the requested key`() =
        runBlocking {
            val store = SharedPrefsDraftStore(context)
            store.save("thread:1", "Первый")
            store.save("thread:2", "Второй")
            store.clear("thread:1")
            assertEquals("", store.load("thread:1"))
            assertEquals("Второй", store.load("thread:2"))
        }

    @Test
    fun `observed drafts reflect saves and clears`() =
        runBlocking {
            val store = SharedPrefsDraftStore(context)
            store.save("thread:1", "Черновик")
            assertEquals(mapOf("thread:1" to "Черновик"), store.observeDrafts().first())
            store.clear("thread:1")
            assertEquals(emptyMap<String, String>(), store.observeDrafts().first())
        }

    @Test
    fun `prune removes drafts of missing threads but keeps address keys`() =
        runBlocking {
            val store = SharedPrefsDraftStore(context)
            store.save("thread:1", "Старый")
            store.save("thread:2", "Живой")
            store.save("address:+79990001122", "Новому номеру")

            store.prune(setOf(2L))

            assertEquals("", store.load("thread:1"))
            assertEquals("Живой", store.load("thread:2"))
            assertEquals("Новому номеру", store.load("address:+79990001122"))
            assertEquals("", SharedPrefsDraftStore(context).load("thread:1"))
        }
}
