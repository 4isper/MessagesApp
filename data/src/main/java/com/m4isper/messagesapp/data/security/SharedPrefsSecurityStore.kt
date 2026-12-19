package com.m4isper.messagesapp.data.security

import android.content.Context
import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.repository.SecurityStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsSecurityStore(
    context: Context,
) : SecurityStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state =
        MutableStateFlow(
            AppSecurity(
                appLockEnabled = prefs.getBoolean(KEY_LOCK_ENABLED, false),
                pinHash = prefs.getString(KEY_PIN_HASH, "").orEmpty(),
                secureWindow = prefs.getBoolean(KEY_SECURE_WINDOW, false),
            ),
        )

    override fun observeSecurity(): Flow<AppSecurity> = state

    override suspend fun setAppLock(
        enabled: Boolean,
        pinHash: String,
    ) {
        prefs
            .edit()
            .putBoolean(KEY_LOCK_ENABLED, enabled)
            .putString(KEY_PIN_HASH, pinHash)
            .apply()
        state.value = state.value.copy(appLockEnabled = enabled, pinHash = pinHash)
    }

    override suspend fun setSecureWindow(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SECURE_WINDOW, enabled).apply()
        state.value = state.value.copy(secureWindow = enabled)
    }

    private companion object {
        const val PREFS_NAME = "security"
        const val KEY_LOCK_ENABLED = "app_lock_enabled"
        const val KEY_PIN_HASH = "app_lock_pin_hash"
        const val KEY_SECURE_WINDOW = "secure_window"
    }
}
