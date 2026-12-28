package com.m4isper.messagesapp

import android.app.UiAutomation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.ParcelFileDescriptor
import android.provider.Telephony
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Подготовка эмулятора или устройства к инструментальным тестам: приложение должно
 * быть SMS-приложением по умолчанию с выданными разрешениями, а тестовые SMS
 * вставляются прямо в системный провайдер (как это делает приём входящих).
 */
object DeviceSmsSupport {
    const val APP_PACKAGE = "com.m4isper.messagesapp"

    private val PERMISSIONS =
        listOf(
            "READ_SMS",
            "SEND_SMS",
            "RECEIVE_SMS",
            "RECEIVE_MMS",
            "READ_CONTACTS",
            "READ_PHONE_STATE",
            "POST_NOTIFICATIONS",
        )

    /** Выдаёт разрешения и роль SMS по умолчанию, если их ещё нет. */
    fun ensureRoleAndPermissions() {
        PERMISSIONS.forEach { permission ->
            shell("pm grant $APP_PACKAGE android.permission.$permission")
        }
        if (APP_PACKAGE !in shell("cmd role get-role-holders android.app.role.SMS")) {
            shell("cmd role add-role-holder android.app.role.SMS $APP_PACKAGE")
        }
        check(APP_PACKAGE in shell("cmd role get-role-holders android.app.role.SMS")) {
            "Приложение не стало SMS-приложением по умолчанию"
        }
    }

    /** Вставляет входящее SMS от [address] и возвращает id сообщения в провайдере. */
    fun insertIncomingSms(
        context: Context,
        address: String,
        body: String,
        date: Long = System.currentTimeMillis(),
    ): Long {
        val values =
            ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, date)
                put(Telephony.Sms.DATE_SENT, date)
                put(Telephony.Sms.READ, 0)
                put(Telephony.Sms.SEEN, 0)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            }
        val uri =
            context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
                ?: error("Провайдер не принял тестовое SMS")
        return ContentUris.parseId(uri)
    }

    /** Номер ветки, в которую провайдер положил сообщение [messageId]. */
    fun threadIdOf(
        context: Context,
        messageId: Long,
    ): Long {
        val projection = arrayOf(Telephony.Sms.THREAD_ID)
        context.contentResolver
            .query(
                Telephony.Sms.CONTENT_URI,
                projection,
                "${Telephony.Sms._ID} = ?",
                arrayOf(messageId.toString()),
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) return cursor.getLong(0)
            }
        error("У сообщения $messageId нет ветки")
    }

    /** Сколько сообщений осталось в ветке [threadId] (проверка, что отмена не удалила чат). */
    fun messageCountInThread(
        context: Context,
        threadId: Long,
    ): Int {
        val projection = arrayOf(Telephony.Sms._ID)
        context.contentResolver
            .query(
                Telephony.Sms.CONTENT_URI,
                projection,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString()),
                null,
            )?.use { cursor -> return cursor.count }
        return 0
    }

    /** Убирает за тестом вставленное сообщение. */
    fun deleteMessage(
        context: Context,
        messageId: Long,
    ) {
        context.contentResolver.delete(
            Telephony.Sms.CONTENT_URI,
            "${Telephony.Sms._ID} = ?",
            arrayOf(messageId.toString()),
        )
    }

    private fun shell(command: String): String {
        val uiAutomation: UiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val output = uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { reader -> reader.readText() }
    }
}
