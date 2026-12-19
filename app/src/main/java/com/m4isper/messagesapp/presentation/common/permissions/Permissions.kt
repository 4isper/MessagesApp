package com.m4isper.messagesapp.presentation.common.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

fun hasPermission(
    context: Context,
    permission: String,
): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

/** Без этих трёх разрешений приложение не может ни читать, ни отправлять SMS. */
val coreSmsPermissions: List<String> =
    listOf(
        Manifest.permission.READ_SMS,
        Manifest.permission.SEND_SMS,
        Manifest.permission.RECEIVE_SMS,
    )

fun hasCoreSmsPermissions(context: Context): Boolean = coreSmsPermissions.all { hasPermission(context, it) }

/**
 * Полный набор разрешений первого запуска: SMS, MMS, контакты, телефон (список
 * SIM для выбора карты) и уведомления. Отказ от контактов или телефона не
 * блокирует приложение: имена не подставляются, отправка идёт через SIM по умолчанию.
 */
fun smsPermissionsToRequest(): Array<String> =
    buildList {
        addAll(coreSmsPermissions)
        add(Manifest.permission.RECEIVE_MMS)
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

fun Context.openAppSettings() {
    val intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}
