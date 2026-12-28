package com.m4isper.messagesapp.presentation.shortcuts

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.service.quicksettings.TileService
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.intent.StartAction
import com.m4isper.messagesapp.presentation.intent.startActionOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class NewMessageTileServiceTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `tile is exported with the quick settings permission and label`() {
        val resolved =
            context.packageManager
                .queryIntentServices(
                    Intent(TileService.ACTION_QS_TILE).setPackage(context.packageName),
                    PackageManager.GET_META_DATA,
                ).single()
        val info = resolved.serviceInfo
        assertEquals(NewMessageTileService::class.java.name, info.name)
        assertTrue(info.exported)
        assertEquals(Manifest.permission.BIND_QUICK_SETTINGS_TILE, info.permission)
        assertEquals(context.getString(R.string.tile_new_message), info.loadLabel(context.packageManager).toString())
    }

    @Test
    fun `new message intent opens the new message flow`() {
        assertEquals(StartAction.NewMessage, startActionOf(newMessageIntent(context)))
    }
}
