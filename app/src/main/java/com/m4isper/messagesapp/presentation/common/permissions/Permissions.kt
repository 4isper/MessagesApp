package com.m4isper.messagesapp.presentation.common.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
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

/**
 * Магазины, установка из которых для Android 13+ считается доверенной: только для них
 * система не включает «ограниченные настройки» на SMS и журнал звонков.
 */
private val trustedInstallers: Set<String> =
    setOf(
        "com.android.vending",
        "com.sec.android.app.samsungapps",
        "com.huawei.appmarket",
        "com.xiaomi.market",
        "com.heytap.market",
        "com.oppo.market",
        "com.bbk.appstore",
        "com.hihonor.appmarket",
    )

/**
 * Нужно ли объяснять пользователю про «Разрешить ограниченные настройки»: Android 13+
 * блокирует SMS-разрешения приложениям, установленным не из доверенного магазина
 * (APK, adb, браузер, мессенджер или сторонний магазин вроде RuStore и APKPure), пока это
 * не включено в «О приложении».
 */
fun shouldExplainRestrictedSettings(
    sdkInt: Int,
    installerPackage: String?,
    isSystemApp: Boolean,
): Boolean =
    sdkInt >= Build.VERSION_CODES.TIRAMISU &&
        !isSystemApp &&
        installerPackage !in trustedInstallers

/** Ответ для экрана первого запуска: установлено ли приложение на Android 13+ не из магазина. */
fun needsRestrictedSettingsHelp(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isInstalledOutsideTrustedStore(context)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun isInstalledOutsideTrustedStore(context: Context): Boolean {
    val isSystemApp = context.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
    val installerPackage =
        context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
    return shouldExplainRestrictedSettings(Build.VERSION.SDK_INT, installerPackage, isSystemApp)
}
