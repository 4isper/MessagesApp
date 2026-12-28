package com.m4isper.messagesapp.data.folders

import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsChatFolderStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `folders and assignments survive a new store instance`() =
        runTest {
            val store = SharedPrefsChatFolderStore(context)
            store.setFolders(
                ChatFolders(
                    folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа")),
                    assignments = mapOf(7L to "f1", 8L to "f2"),
                ),
            )

            val restored = SharedPrefsChatFolderStore(context).observeFolders().first()

            assertEquals(listOf("Семья", "Работа"), restored.folders.map { it.name })
            assertEquals(mapOf(7L to "f1", 8L to "f2"), restored.assignments)
        }

    @Test
    fun `unknown folder assignments are dropped on write and read`() =
        runTest {
            val store = SharedPrefsChatFolderStore(context)
            store.setFolders(
                ChatFolders(
                    folders = listOf(ChatFolder("f1", "Семья")),
                    assignments = mapOf(7L to "f1", 8L to "missing"),
                ),
            )

            assertEquals(mapOf(7L to "f1"), store.observeFolders().first().assignments)
        }

    @Test
    fun `prune removes assignments of missing threads and keeps live ones`() =
        runTest {
            val store = SharedPrefsChatFolderStore(context)
            store.setFolders(
                ChatFolders(
                    folders = listOf(ChatFolder("f1", "Семья")),
                    assignments = mapOf(7L to "f1", 8L to "f1"),
                ),
            )

            store.prune(setOf(7L))

            val restored = SharedPrefsChatFolderStore(context).observeFolders().first()
            assertEquals(mapOf(7L to "f1"), restored.assignments)
            assertEquals(1, restored.folders.size)
            assertTrue(restored.assignments.containsKey(7L))
        }
}
