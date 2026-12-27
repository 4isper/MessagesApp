package com.m4isper.messagesapp.data.sim

import android.Manifest
import android.app.Application
import android.telephony.SubscriptionManager
import com.m4isper.messagesapp.domain.model.SimInfo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSubscriptionManager

@RunWith(RobolectricTestRunner::class)
class SimRepositoryImplTest {
    private val application: Application = RuntimeEnvironment.getApplication()
    private val manager = requireNotNull(application.getSystemService(SubscriptionManager::class.java))
    private val repository = SimRepositoryImpl(application)

    private fun grantPhoneState() {
        shadowOf(application).grantPermissions(Manifest.permission.READ_PHONE_STATE)
    }

    @Test
    fun `active sims are mapped to domain models`() =
        runBlocking {
            grantPhoneState()
            shadowOf(manager).setActiveSubscriptionInfos(
                simInfo(id = 1, displayName = "Личная", carrierName = "MTS"),
                simInfo(id = 2, displayName = "Рабочая", carrierName = "Beeline"),
            )

            assertEquals(
                listOf(
                    SimInfo(subscriptionId = 1, displayName = "Личная", carrierName = "MTS"),
                    SimInfo(subscriptionId = 2, displayName = "Рабочая", carrierName = "Beeline"),
                ),
                repository.activeSims(),
            )
        }

    @Test
    fun `no active sims gives an empty list`() =
        runBlocking {
            grantPhoneState()

            assertEquals(emptyList<SimInfo>(), repository.activeSims())
        }

    @Test
    fun `missing phone state permission gives an empty list without querying subscriptions`() =
        runBlocking {
            shadowOf(application).denyPermissions(Manifest.permission.READ_PHONE_STATE)
            shadowOf(manager).setActiveSubscriptionInfos(simInfo(id = 1, displayName = "Личная", carrierName = "MTS"))

            assertEquals(emptyList<SimInfo>(), repository.activeSims())
        }

    @Test
    fun `denied subscription list gives an empty list`() =
        runBlocking {
            grantPhoneState()
            shadowOf(manager).setThrowException(SecurityException("denied"))

            assertEquals(emptyList<SimInfo>(), repository.activeSims())
        }

    private fun simInfo(
        id: Int,
        displayName: String,
        carrierName: String,
    ) = ShadowSubscriptionManager.SubscriptionInfoBuilder
        .newBuilder()
        .setId(id)
        .setDisplayName(displayName)
        .setCarrierName(carrierName)
        .buildSubscriptionInfo()

    @Test
    fun `system default sim without permission is null`() =
        runBlocking {
            shadowOf(application).denyPermissions(Manifest.permission.READ_PHONE_STATE)

            assertNull(repository.defaultSmsSimId())
        }
}
