package com.m4isper.messagesapp.presentation.conversations.components

import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.ui.components.SwipeActions
import com.m4isper.messagesapp.ui.components.SwipeAvailability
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
    private val active =
        SwipeAvailability(
            canArchive = true,
            canDelete = true,
            canBlock = true,
            canMarkRead = true,
        )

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
    fun `read mark is only available for unread conversations`() {
        assertEquals(SwipeAction.MARK_READ, SwipeAction.MARK_READ.availableWith(active))
        assertEquals(
            SwipeAction.NONE,
            SwipeAction.MARK_READ.availableWith(active.copy(canMarkRead = false)),
        )
    }

    @Test
    fun `mark unread is only available where the row can become unread`() {
        assertEquals(
            SwipeAction.MARK_UNREAD,
            SwipeAction.MARK_UNREAD.availableWith(active.copy(canMarkUnread = true)),
        )
        assertEquals(SwipeAction.NONE, SwipeAction.MARK_UNREAD.availableWith(active))
        assertEquals(
            SwipeAction.NONE,
            SwipeAction.MARK_UNREAD.availableWith(active.copy(canMarkUnread = true, isArchived = true)),
        )
    }

    @Test
    fun `block and mark actions are off inside the archive`() {
        val archived = active.copy(isArchived = true, canMarkUnread = true)
        assertEquals(SwipeAction.NONE, SwipeAction.BLOCK.availableWith(archived))
        assertEquals(SwipeAction.NONE, SwipeAction.MARK_READ.availableWith(archived))
        assertEquals(SwipeAction.NONE, SwipeAction.MARK_UNREAD.availableWith(archived))
    }

    @Test
    fun `archive stays available in the archive to unarchive the row`() {
        assertEquals(
            SwipeAction.ARCHIVE,
            SwipeAction.ARCHIVE.availableWith(active.copy(isArchived = true)),
        )
        assertEquals(
            SwipeAction.NONE,
            SwipeAction.ARCHIVE.availableWith(active.copy(canArchive = false)),
        )
    }

    @Test
    fun `labels and icons cover every action`() {
        assertEquals(R.string.conversations_menu_archive, SwipeAction.ARCHIVE.labelRes())
        assertEquals(R.string.conversations_menu_unarchive, SwipeAction.ARCHIVE.labelRes(archived = true))
        assertEquals(R.string.delete, SwipeAction.DELETE.labelRes())
        assertEquals(R.string.notification_action_mark_read, SwipeAction.MARK_READ.labelRes())
        assertEquals(R.string.conversations_menu_mark_unread, SwipeAction.MARK_UNREAD.labelRes())
        assertEquals(R.string.settings_swipe_none, SwipeAction.NONE.labelRes())
        assertNull(SwipeAction.NONE.icon())
    }

    @Test
    fun `call pin and mute swipe actions need their availability`() {
        val withNew = active.copy(canCall = true, canPin = true, canMute = true)

        assertEquals(SwipeAction.CALL, SwipeAction.CALL.availableWith(withNew))
        assertEquals(SwipeAction.PIN, SwipeAction.PIN.availableWith(withNew))
        assertEquals(SwipeAction.MUTE, SwipeAction.MUTE.availableWith(withNew))
        assertEquals(SwipeAction.NONE, SwipeAction.CALL.availableWith(active))
        assertEquals(SwipeAction.NONE, SwipeAction.PIN.availableWith(active))
        assertEquals(SwipeAction.NONE, SwipeAction.MUTE.availableWith(active))
        // В архиве звонок остаётся доступным, закрепление и беззвучность — нет.
        assertEquals(SwipeAction.CALL, SwipeAction.CALL.availableWith(withNew.copy(isArchived = true)))
        assertEquals(SwipeAction.NONE, SwipeAction.PIN.availableWith(withNew.copy(isArchived = true)))
        assertEquals(SwipeAction.NONE, SwipeAction.MUTE.availableWith(withNew.copy(isArchived = true)))
    }

    @Test
    fun `labels and icons follow pinned and muted state`() {
        assertEquals(R.string.notification_action_call, SwipeAction.CALL.labelRes())
        assertEquals(R.string.conversations_menu_pin, SwipeAction.PIN.labelRes(pinned = false))
        assertEquals(R.string.conversations_menu_unpin, SwipeAction.PIN.labelRes(pinned = true))
        assertEquals(R.string.conversations_menu_mute, SwipeAction.MUTE.labelRes(muted = false))
        assertEquals(R.string.conversations_menu_unmute, SwipeAction.MUTE.labelRes(muted = true))
        assertTrue(SwipeAction.CALL.icon() != null)
        assertTrue(SwipeAction.PIN.icon() != null)
        assertTrue(SwipeAction.MUTE.icon(muted = false) != SwipeAction.MUTE.icon(muted = true))
    }
}
