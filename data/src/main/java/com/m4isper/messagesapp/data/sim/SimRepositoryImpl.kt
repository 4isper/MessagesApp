package com.m4isper.messagesapp.data.sim

import android.content.Context
import android.telephony.SubscriptionManager
import android.util.Log
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.repository.SimRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Активные SIM-карты через системный SubscriptionManager. Без READ_PHONE_STATE
 * система не отдаёт список — тогда возвращается пустой список, а приложение
 * отправляет через SIM по умолчанию.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SimRepositoryImpl(
    private val context: Context,
) : SimRepository {
    override suspend fun activeSims(): List<SimInfo> =
        withContext(Dispatchers.IO) {
            val manager = context.getSystemService(SubscriptionManager::class.java) ?: return@withContext emptyList()
            try {
                manager.activeSubscriptionInfoList.orEmpty().map { info ->
                    SimInfo(
                        subscriptionId = info.subscriptionId,
                        displayName = info.displayName?.toString().orEmpty(),
                        carrierName = info.carrierName?.toString().orEmpty(),
                    )
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Subscription list requires READ_PHONE_STATE", e)
                emptyList()
            }
        }

    private companion object {
        const val TAG = "SimRepositoryImpl"
    }
}
