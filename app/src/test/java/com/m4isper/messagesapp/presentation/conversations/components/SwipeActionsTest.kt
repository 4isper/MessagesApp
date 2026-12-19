package com.m4isper.messagesapp.presentation.conversations.components

import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.ui.components.SwipeActions
import com.m4isper.messagesapp.ui.components.availableWith
import com.m4isper.messagesapp.ui.components.icon
import com.m4isper.messagesapp.ui.components.labelRes
import com.m4isper.messagesapp.ui.components.sides
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SwipeActionsTest {
    @Test
    fun `ltr puts the start action on the right and the end action on the left`() {
        val sides = SwipeActions(start = SwipeAction.ARCHIVE, end = SwipeAction.DELETE).sides(rtl = false)

        assertEquals(SwipeAction.ARCHIVE, sides.right)
        assertEquals(SwipeAction.DELETE, sides.left)
        assertTrue(sides.rightIsStart)
    }

    @Test
    fun `rtl mirrors the edges`() {
        val sides = SwipeActions(start = SwipeAction.ARCHIVE, end = SwipeAction.DELETE).sides(rtl = true)

        assertEquals(SwipeAction.ARCHIVE, sides.left)
        assertEquals(SwipeAction.DELETE, sides.right)
        assertFalse(sides.rightIsStart)
    }

    @Test
    fun `defaults archive from the start and delete from the end`() {
        val swipe = SwipeActions()

        assertEquals(SwipeAction.ARCHIVE, swipe.start)
        assertEquals(SwipeAction.DELETE, swipe.end)
    }

    @Test
    fun `read conversation cannot be swiped to mark read`() {
        assertEquals(
            SwipeAction.NONE,
            SwipeAction.MARK_READ.availableWith(
                isArchived = false,
                canArchive = true,
                canDelete = true,
                canBlock = true,
                canMarkRead = false,
            ),
        )
        assertEquals(
            SwipeAction.MARK_READ,
            SwipeAction.MARK_READ.availableWith(
                isArchived = false,
                canArchive = true,
                canDelete = true,
                canBlock = true,
                canMarkRead = true,
            ),
        )
    }

    @Test
    fun `block and mark read are off inside the archive`() {
        assertEquals(
            SwipeAction.NONE,
            SwipeAction.BLOCK.availableWith(
                isArchived = true,
                canArchive = true,
                canDelete = true,
                canBlock = true,
                canMarkRead = true,
            ),
        )
        assertEquals(
            SwipeAction.NONE,
            SwipeAction.MARK_READ.availableWith(
                isArchived = true,
                canArchive = true,
                canDelete = true,
                canBlock = true,
                canMarkRead = true,
            ),
        )
    }

    @Test
    fun `archive stays available in the archive to unarchive the row`() {
        assertEquals(
            SwipeAction.ARCHIVE,
            SwipeAction.ARCHIVE.availableWith(
                isArchived = true,
                canArchive = true,
                canDelete = true,
                canBlock = false,
                canMarkRead = false,
            ),
        )
        assertEquals(
            SwipeAction.NONE,
            SwipeAction.ARCHIVE.availableWith(
                isArchived = false,
                canArchive = false,
                canDelete = true,
                canBlock = true,
                canMarkRead = false,
            ),
        )
    }

    @Test
    fun `archive label flips to unarchive inside the archive`() {
        assertEquals(R.string.conversations_menu_archive, SwipeAction.ARCHIVE.labelRes())
        assertEquals(R.string.conversations_menu_unarchive, SwipeAction.ARCHIVE.labelRes(archived = true))
        assertEquals(R.string.delete, SwipeAction.DELETE.labelRes())
        assertEquals(R.string.notification_action_mark_read, SwipeAction.MARK_READ.labelRes())
        assertEquals(R.string.settings_swipe_none, SwipeAction.NONE.labelRes())
        assertNull(SwipeAction.NONE.icon())
    }
}
