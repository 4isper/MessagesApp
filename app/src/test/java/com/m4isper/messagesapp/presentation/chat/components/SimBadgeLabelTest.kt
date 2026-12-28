package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SimBadgeLabelTest {
    @get:Rule
    val compose = createComposeRule()

    private val sims =
        listOf(
            SimInfo(subscriptionId = 1, displayName = "Личная", carrierName = "MTS"),
            SimInfo(subscriptionId = 2, displayName = "Рабочая", carrierName = "Beeline"),
            SimInfo(subscriptionId = 3, displayName = "", carrierName = ""),
        )

    private fun labelFor(
        chosen: Int?,
        default: Int?,
        cards: List<SimInfo> = sims,
    ): String? {
        var result: String? = null
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                result = simBadgeLabel(cards, chosen, default)
            }
        }
        compose.waitForIdle()
        return result
    }

    @Test
    fun `single sim has no badge`() {
        val only = listOf(SimInfo(subscriptionId = 1, displayName = "Личная"))
        assertNull(labelFor(chosen = null, default = null, cards = only))
    }

    @Test
    fun `default label without app default`() {
        assertEquals("Default SIM", labelFor(chosen = null, default = null))
    }

    @Test
    fun `default label includes known default sim`() {
        assertEquals("Default SIM (Рабочая)", labelFor(chosen = null, default = 2))
    }

    @Test
    fun `chosen sim returns its label`() {
        assertEquals("Рабочая", labelFor(chosen = 2, default = null))
    }

    @Test
    fun `unknown chosen sim falls back to default`() {
        assertEquals("Default SIM (Личная)", labelFor(chosen = 99, default = 1))
    }

    @Test
    fun `nameless sim falls back to position`() {
        assertEquals("SIM 3", labelFor(chosen = 3, default = null))
    }
}
