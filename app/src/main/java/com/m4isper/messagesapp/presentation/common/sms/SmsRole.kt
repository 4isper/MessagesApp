package com.m4isper.messagesapp.presentation.common.sms

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/** Является ли приложение SMS-приложением по умолчанию (держателем роли ROLE_SMS). */
fun isDefaultSmsApp(context: Context): Boolean {
    val roleManager = context.getSystemService(RoleManager::class.java)
    if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
        return roleManager.isRoleHeld(RoleManager.ROLE_SMS)
    }
    return Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
}

/** Системный диалог назначения роли SMS-приложения; null, если роль недоступна. */
fun defaultSmsRoleIntent(context: Context): Intent? =
    context
        .getSystemService(RoleManager::class.java)
        ?.takeIf { it.isRoleAvailable(RoleManager.ROLE_SMS) }
        ?.createRequestRoleIntent(RoleManager.ROLE_SMS)
