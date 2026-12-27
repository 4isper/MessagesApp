package com.m4isper.messagesapp.data.sim

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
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
            readActiveSims()
        }

    override suspend fun defaultSmsSimId(): Int? =
        withContext(Dispatchers.IO) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return@withContext null
            }
            try {
                SubscriptionManager
                    .getDefaultSmsSubscriptionId()
                    .takeIf { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID }
            } catch (e: SecurityException) {
                Log.w(TAG, "Default SMS subscription requires READ_PHONE_STATE", e)
                null
            }
        }

    /**
     * Читает активные подписки. Разрешение READ_PHONE_STATE проверяется явно выше,
     * но lint не видит проверку перед свойством SubscriptionManager, поэтому
     * предупреждение подавлено; гонку прав дополнительно ловит SecurityException.
     */
    @SuppressLint("MissingPermission")
    private fun readActiveSims(): List<SimInfo> {
        val manager = context.getSystemService(SubscriptionManager::class.java)
        if (manager == null ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return emptyList()
        }
        return try {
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
