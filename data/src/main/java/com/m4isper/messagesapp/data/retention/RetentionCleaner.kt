package com.m4isper.messagesapp.data.retention

import android.content.ContentUris
import android.content.Context
import com.m4isper.messagesapp.data.sms.SmsColumns
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.data.storage.MmsPhotoCompressor
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.Retention
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.util.ignoreFailure
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Удаляет из провайдера сообщения, истёкшие по сроку хранения, и старые
 * входящие коды подтверждения, а также подчищает временные PDU-файлы MMS.
 */
@Inject
@SingleIn(AppScope::class)
class RetentionCleaner(
    private val context: Context,
    private val settingsStore: SettingsStore,
) {
    suspend fun clean(nowMillis: Long = System.currentTimeMillis()): Int =
        withContext(Dispatchers.IO) {
            val settings = settingsStore.observeSettings().first()
            var deleted = 0
            if (settings.retentionDays > Retention.OFF || settings.autoDeleteOtp) {
                deleted += deleteExpiredSms(settings, nowMillis)
            }
            if (settings.retentionDays > Retention.OFF) {
                deleted += deleteExpiredMms(settings.retentionDays, nowMillis)
            }
            deleteStaleTempFiles(nowMillis)
            if (settings.autoCompressOldMmsPhotos) {
                ignoreFailure {
                    MmsPhotoCompressor(context.contentResolver).compress(
                        quality = settings.mmsQuality,
                        olderThanMillis = nowMillis - AUTO_COMPRESS_AGE_MILLIS,
                    )
                }
            }
            deleted
        }

    private fun deleteExpiredSms(
        settings: AppSettings,
        nowMillis: Long,
    ): Int {
        val threshold = smsThreshold(settings, nowMillis) ?: return 0
        val ids = mutableListOf<Long>()
        val projection = arrayOf(SmsColumns.ID, SmsColumns.BODY, SmsColumns.DATE)
        context.contentResolver
            .query(SmsUris.SMS, projection, "${SmsColumns.DATE} < ?", arrayOf(threshold.toString()), null)
            ?.use { cursor ->
                while (cursor.moveToNext()) {
                    val message = smsMessage(cursor.getLong(0), cursor.getString(1).orEmpty(), cursor.getLong(2))
                    if (Retention.shouldDelete(message, nowMillis, settings.retentionDays, settings.autoDeleteOtp)) {
                        ids += message.id
                    }
                }
            }
        return deleteIds(SmsUris.SMS, ids)
    }

    private fun smsThreshold(
        settings: AppSettings,
        nowMillis: Long,
    ): Long? {
        val retentionCutoff =
            if (settings.retentionDays > Retention.OFF) {
                nowMillis - settings.retentionDays * MILLIS_PER_DAY
            } else {
                null
            }
        val otpCutoff = if (settings.autoDeleteOtp) nowMillis - Retention.OTP_TTL_MILLIS else null
        return listOfNotNull(retentionCutoff, otpCutoff).maxOrNull()
    }

    private fun smsMessage(
        id: Long,
        body: String,
        date: Long,
    ): Message =
        Message(
            id = id,
            threadId = 0L,
            address = "",
            body = body,
            timestampMillis = date,
            direction = MessageDirection.INCOMING,
            status = MessageStatus.RECEIVED,
            isRead = true,
        )

    private fun deleteExpiredMms(
        retentionDays: Int,
        nowMillis: Long,
    ): Int {
        val cutoff = nowMillis - retentionDays * MILLIS_PER_DAY
        val ids = mutableListOf<Long>()
        context.contentResolver
            .query(SmsUris.MMS, arrayOf(SmsColumns.ID), "${SmsColumns.DATE} < ?", arrayOf(cutoff.toString()), null)
            ?.use { cursor ->
                while (cursor.moveToNext()) ids += cursor.getLong(0)
            }
        return deleteIds(SmsUris.MMS, ids)
    }

    private fun deleteIds(
        base: android.net.Uri,
        ids: List<Long>,
    ): Int =
        ids.sumOf { id ->
            runCatching { context.contentResolver.delete(ContentUris.withAppendedId(base, id), null, null) }
                .getOrDefault(0)
        }

    private fun deleteStaleTempFiles(nowMillis: Long) {
        val cutoff = nowMillis - STALE_FILE_AGE_MILLIS
        val dir = File(context.filesDir, MMS_DIR)
        dir.listFiles().orEmpty().forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) ignoreFailure { file.delete() }
        }
    }

    private companion object {
        const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
        const val STALE_FILE_AGE_MILLIS = 7L * MILLIS_PER_DAY
        const val MMS_DIR = "mms"
    }
}

private const val AUTO_COMPRESS_AGE_MILLIS = 30L * 24L * 60L * 60L * 1000L
