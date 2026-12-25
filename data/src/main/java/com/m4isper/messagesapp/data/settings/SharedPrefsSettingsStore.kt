package com.m4isper.messagesapp.data.settings

import android.content.Context
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.AutoBackup
import com.m4isper.messagesapp.domain.model.AutoReply
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.MessageSignature
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.QuietHours
import com.m4isper.messagesapp.domain.model.Retention
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.model.UnreadReminder
import com.m4isper.messagesapp.domain.repository.SettingsStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Настройки в приватных SharedPreferences: один файл на всё приложение.
 * Состояние читается синхронно при создании и обновляется сразу после записи,
 * чтобы тема и переключатели не ждали диск.
 */
@Suppress("TooManyFunctions") // Осознанно: один стор на все локальные настройки.
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsSettingsStore(
    context: Context,
) : SettingsStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read(prefs))

    override fun observeSettings(): Flow<AppSettings> = state

    override suspend fun setThemeMode(mode: ThemeMode) {
        update { it.copy(themeMode = mode) }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        update { it.copy(dynamicColor = enabled) }
    }

    override suspend fun setAmoledBlack(enabled: Boolean) {
        update { it.copy(amoledBlack = enabled) }
    }

    override suspend fun setAccentColor(color: AccentColor) {
        update { it.copy(accentColor = color) }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        update { it.copy(notificationsEnabled = enabled) }
    }

    override suspend fun setDefaultSimId(subscriptionId: Int?) {
        update { it.copy(defaultSimId = subscriptionId) }
    }

    override suspend fun setAppLanguage(language: String) {
        update { it.copy(appLanguage = language) }
    }

    override suspend fun setSwipeStartAction(action: SwipeAction) {
        update { it.copy(swipeStartAction = action) }
    }

    override suspend fun setSwipeEndAction(action: SwipeAction) {
        update { it.copy(swipeEndAction = action) }
    }

    override suspend fun setUnreadReminderMinutes(minutes: Int) {
        update { it.copy(unreadReminderMinutes = UnreadReminder.normalize(minutes)) }
    }

    override suspend fun setChatTextSize(size: ChatTextSize) {
        update { it.copy(chatTextSize = size) }
    }

    override suspend fun setRetentionDays(days: Int) {
        update { it.copy(retentionDays = Retention.normalizeDays(days)) }
    }

    override suspend fun setAutoDeleteOtp(enabled: Boolean) {
        update { it.copy(autoDeleteOtp = enabled) }
    }

    override suspend fun setAutoBackupIntervalDays(days: Int) {
        update { it.copy(autoBackupIntervalDays = AutoBackup.normalizeInterval(days)) }
    }

    override suspend fun setAutoBackupFolderUri(uri: String) {
        update { it.copy(autoBackupFolderUri = uri) }
    }

    override suspend fun setAutoBackupLastAtMillis(millis: Long) {
        update { it.copy(autoBackupLastAtMillis = millis) }
    }

    override suspend fun setAutoBackupPassword(password: String) {
        update { it.copy(autoBackupPassword = password) }
    }

    override suspend fun setQuietHoursEnabled(enabled: Boolean) {
        update { it.copy(quietHoursEnabled = enabled) }
    }

    override suspend fun setQuietHoursStart(minutes: Int) {
        update { it.copy(quietHoursStartMinutes = QuietHours.normalizeMinutes(minutes)) }
    }

    override suspend fun setQuietHoursEnd(minutes: Int) {
        update { it.copy(quietHoursEndMinutes = QuietHours.normalizeMinutes(minutes)) }
    }

    override suspend fun setAutoBackupLastFailedAtMillis(millis: Long) {
        update { it.copy(autoBackupLastFailedAtMillis = millis.coerceAtLeast(0L)) }
    }

    override suspend fun setAutoBackupLastBytes(bytes: Long) {
        update { it.copy(autoBackupLastBytes = bytes.coerceAtLeast(0L)) }
    }

    override suspend fun setMmsQuality(quality: MmsQuality) {
        update { it.copy(mmsQuality = quality) }
    }

    override suspend fun setAutoCompressOldMmsPhotos(enabled: Boolean) {
        update { it.copy(autoCompressOldMmsPhotos = enabled) }
    }

    override suspend fun setAutoReplyEnabled(enabled: Boolean) {
        update { it.copy(autoReplyEnabled = enabled) }
    }

    override suspend fun setAutoRetryFailed(enabled: Boolean) {
        update { it.copy(autoRetryFailed = enabled) }
    }

    override suspend fun setAutoReplyText(text: String) {
        update { it.copy(autoReplyText = AutoReply.normalizeText(text)) }
    }

    override suspend fun setAutoReplyStart(minutes: Int) {
        update { it.copy(autoReplyStartMinutes = QuietHours.normalizeMinutes(minutes)) }
    }

    override suspend fun setAutoReplyEnd(minutes: Int) {
        update { it.copy(autoReplyEndMinutes = QuietHours.normalizeMinutes(minutes)) }
    }

    override suspend fun setQuietHoursWeekendEnabled(enabled: Boolean) {
        update { it.copy(quietHoursWeekendEnabled = enabled) }
    }

    override suspend fun setQuietHoursWeekendStart(minutes: Int) {
        update { it.copy(quietHoursWeekendStartMinutes = QuietHours.normalizeMinutes(minutes)) }
    }

    override suspend fun setQuietHoursWeekendEnd(minutes: Int) {
        update { it.copy(quietHoursWeekendEndMinutes = QuietHours.normalizeMinutes(minutes)) }
    }

    override suspend fun setQuietHoursSkipImportant(enabled: Boolean) {
        update { it.copy(quietHoursSkipImportant = enabled) }
    }

    override suspend fun setAutoReplyContactsOnly(enabled: Boolean) {
        update { it.copy(autoReplyContactsOnly = enabled) }
    }

    override suspend fun setSignatureEnabled(enabled: Boolean) {
        update { it.copy(signatureEnabled = enabled) }
    }

    override suspend fun setSignatureText(text: String) {
        update { it.copy(signatureText = MessageSignature.normalize(text)) }
    }

    override suspend fun setSimSoundUri(
        subscriptionId: Int,
        uri: String?,
    ) {
        if (subscriptionId < 0) return
        val normalized = uri?.trim()?.takeIf { it.isNotEmpty() }
        update { current ->
            val next =
                if (normalized == null) {
                    current.simSoundUris - subscriptionId
                } else {
                    current.simSoundUris + (subscriptionId to normalized)
                }
            current.copy(simSoundUris = next)
        }
    }

    override suspend fun setSimVibration(
        subscriptionId: Int,
        enabled: Boolean,
    ) {
        if (subscriptionId < 0) return
        update { current ->
            val next =
                if (enabled) {
                    current.simVibrationOff - subscriptionId
                } else {
                    current.simVibrationOff + subscriptionId
                }
            current.copy(simVibrationOff = next)
        }
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        val current = state.value
        val next = transform(current)
        if (next == current) return
        val editor = prefs.edit()
        writeTo(editor, next)
        editor.apply()
        state.value = next
    }

    private fun writeTo(
        editor: android.content.SharedPreferences.Editor,
        next: AppSettings,
    ) {
        editor
            .putString(KEY_THEME_MODE, next.themeMode.name)
            .putBoolean(KEY_DYNAMIC_COLOR, next.dynamicColor)
            .putBoolean(KEY_AMOLED_BLACK, next.amoledBlack)
            .putString(KEY_ACCENT_COLOR, next.accentColor.name)
            .putBoolean(KEY_NOTIFICATIONS, next.notificationsEnabled)
            .putString(KEY_APP_LANGUAGE, next.appLanguage)
            .putString(KEY_SWIPE_START, next.swipeStartAction.name)
            .putString(KEY_SWIPE_END, next.swipeEndAction.name)
            .putInt(KEY_UNREAD_REMINDER_MINUTES, next.unreadReminderMinutes)
            .putString(KEY_CHAT_TEXT_SIZE, next.chatTextSize.name)
            .putInt(KEY_RETENTION_DAYS, next.retentionDays)
            .putBoolean(KEY_AUTO_DELETE_OTP, next.autoDeleteOtp)
            .putInt(KEY_AUTO_BACKUP_INTERVAL_DAYS, next.autoBackupIntervalDays)
            .putString(KEY_AUTO_BACKUP_FOLDER, next.autoBackupFolderUri)
            .putLong(KEY_AUTO_BACKUP_LAST_AT, next.autoBackupLastAtMillis)
            .putString(KEY_AUTO_BACKUP_PASSWORD, next.autoBackupPassword)
            .putBoolean(KEY_QUIET_HOURS_ENABLED, next.quietHoursEnabled)
            .putInt(KEY_QUIET_HOURS_START, next.quietHoursStartMinutes)
            .putInt(KEY_QUIET_HOURS_END, next.quietHoursEndMinutes)
            .putBoolean(KEY_QUIET_HOURS_WEEKEND_ENABLED, next.quietHoursWeekendEnabled)
            .putInt(KEY_QUIET_HOURS_WEEKEND_START, next.quietHoursWeekendStartMinutes)
            .putInt(KEY_QUIET_HOURS_WEEKEND_END, next.quietHoursWeekendEndMinutes)
            .putBoolean(KEY_QUIET_HOURS_SKIP_IMPORTANT, next.quietHoursSkipImportant)
            .putLong(KEY_AUTO_BACKUP_LAST_FAILED_AT, next.autoBackupLastFailedAtMillis)
            .putLong(KEY_AUTO_BACKUP_LAST_BYTES, next.autoBackupLastBytes)
            .putString(KEY_MMS_QUALITY, next.mmsQuality.name)
            .putBoolean(KEY_AUTO_COMPRESS_OLD_MMS_PHOTOS, next.autoCompressOldMmsPhotos)
            .putBoolean(KEY_AUTO_REPLY_ENABLED, next.autoReplyEnabled)
            .putBoolean(KEY_AUTO_RETRY_FAILED, next.autoRetryFailed)
            .putString(KEY_AUTO_REPLY_TEXT, next.autoReplyText)
            .putInt(KEY_AUTO_REPLY_START, next.autoReplyStartMinutes)
            .putInt(KEY_AUTO_REPLY_END, next.autoReplyEndMinutes)
            .putBoolean(KEY_AUTO_REPLY_CONTACTS_ONLY, next.autoReplyContactsOnly)
        val simId = next.defaultSimId
        if (simId == null) editor.remove(KEY_DEFAULT_SIM) else editor.putInt(KEY_DEFAULT_SIM, simId)
        writeMessageAndSimSettings(editor, next)
    }

    private fun writeMessageAndSimSettings(
        editor: android.content.SharedPreferences.Editor,
        next: AppSettings,
    ) {
        editor
            .putBoolean(KEY_SIGNATURE_ENABLED, next.signatureEnabled)
            .putString(KEY_SIGNATURE_TEXT, next.signatureText)
            .putStringSet(
                KEY_SIM_SOUND_URIS,
                next.simSoundUris.map { (id, uri) -> "$id$SIM_ENTRY_SEPARATOR$uri" }.toSet(),
            ).putStringSet(KEY_SIM_VIBRATION_OFF, next.simVibrationOff.map(Int::toString).toSet())
    }
}

private fun read(prefs: android.content.SharedPreferences): AppSettings =
    readCore(prefs).copy(
        quietHoursWeekendEnabled = prefs.getBoolean(KEY_QUIET_HOURS_WEEKEND_ENABLED, false),
        quietHoursWeekendStartMinutes =
            QuietHours.normalizeMinutes(
                prefs.getInt(KEY_QUIET_HOURS_WEEKEND_START, QuietHours.DEFAULT_WEEKEND_START_MINUTES),
            ),
        quietHoursWeekendEndMinutes =
            QuietHours.normalizeMinutes(
                prefs.getInt(KEY_QUIET_HOURS_WEEKEND_END, QuietHours.DEFAULT_WEEKEND_END_MINUTES),
            ),
        quietHoursSkipImportant = prefs.getBoolean(KEY_QUIET_HOURS_SKIP_IMPORTANT, false),
        autoReplyContactsOnly = prefs.getBoolean(KEY_AUTO_REPLY_CONTACTS_ONLY, false),
        signatureEnabled = prefs.getBoolean(KEY_SIGNATURE_ENABLED, false),
        signatureText = prefs.getString(KEY_SIGNATURE_TEXT, "").orEmpty(),
        simSoundUris = readSimSounds(prefs),
        simVibrationOff = readSimVibrationOff(prefs),
    )

private fun readCore(prefs: android.content.SharedPreferences): AppSettings =
    AppSettings(
        themeMode = readEnum(prefs, KEY_THEME_MODE, ThemeMode.SYSTEM),
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true),
        amoledBlack = prefs.getBoolean(KEY_AMOLED_BLACK, false),
        accentColor = readEnum(prefs, KEY_ACCENT_COLOR, AccentColor.TEAL),
        notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, true),
        defaultSimId = prefs.getInt(KEY_DEFAULT_SIM, NO_SIM).takeIf { it >= 0 },
        appLanguage = prefs.getString(KEY_APP_LANGUAGE, "").orEmpty(),
        swipeStartAction = readEnum(prefs, KEY_SWIPE_START, SwipeAction.DEFAULT_START),
        swipeEndAction = readEnum(prefs, KEY_SWIPE_END, SwipeAction.DEFAULT_END),
        unreadReminderMinutes =
            UnreadReminder.normalize(prefs.getInt(KEY_UNREAD_REMINDER_MINUTES, UnreadReminder.DEFAULT_MINUTES)),
        chatTextSize = readEnum(prefs, KEY_CHAT_TEXT_SIZE, ChatTextSize.NORMAL),
        retentionDays = Retention.normalizeDays(prefs.getInt(KEY_RETENTION_DAYS, Retention.OFF)),
        autoDeleteOtp = prefs.getBoolean(KEY_AUTO_DELETE_OTP, false),
        autoBackupIntervalDays =
            AutoBackup.normalizeInterval(prefs.getInt(KEY_AUTO_BACKUP_INTERVAL_DAYS, AutoBackup.OFF)),
        autoBackupFolderUri = prefs.getString(KEY_AUTO_BACKUP_FOLDER, "").orEmpty(),
        autoBackupLastAtMillis = prefs.getLong(KEY_AUTO_BACKUP_LAST_AT, 0L),
        autoBackupPassword = prefs.getString(KEY_AUTO_BACKUP_PASSWORD, "").orEmpty(),
        quietHoursEnabled = prefs.getBoolean(KEY_QUIET_HOURS_ENABLED, false),
        quietHoursStartMinutes =
            QuietHours.normalizeMinutes(
                prefs.getInt(KEY_QUIET_HOURS_START, QuietHours.DEFAULT_START_MINUTES),
            ),
        quietHoursEndMinutes =
            QuietHours.normalizeMinutes(
                prefs.getInt(KEY_QUIET_HOURS_END, QuietHours.DEFAULT_END_MINUTES),
            ),
        autoBackupLastFailedAtMillis = prefs.getLong(KEY_AUTO_BACKUP_LAST_FAILED_AT, 0L).coerceAtLeast(0L),
        autoBackupLastBytes = prefs.getLong(KEY_AUTO_BACKUP_LAST_BYTES, 0L).coerceAtLeast(0L),
        mmsQuality = MmsQuality.fromName(prefs.getString(KEY_MMS_QUALITY, null)),
        autoCompressOldMmsPhotos = prefs.getBoolean(KEY_AUTO_COMPRESS_OLD_MMS_PHOTOS, false),
        autoReplyEnabled = prefs.getBoolean(KEY_AUTO_REPLY_ENABLED, false),
        autoRetryFailed = prefs.getBoolean(KEY_AUTO_RETRY_FAILED, true),
        autoReplyText = prefs.getString(KEY_AUTO_REPLY_TEXT, "").orEmpty(),
        autoReplyStartMinutes = QuietHours.normalizeMinutes(prefs.getInt(KEY_AUTO_REPLY_START, 0)),
        autoReplyEndMinutes = QuietHours.normalizeMinutes(prefs.getInt(KEY_AUTO_REPLY_END, 0)),
    )

/** Звуки SIM: пары `id|uri`; битые записи пропускаются. */
private fun readSimSounds(prefs: android.content.SharedPreferences): Map<Int, String> =
    prefs
        .getStringSet(KEY_SIM_SOUND_URIS, emptySet())
        .orEmpty()
        .mapNotNull { entry ->
            val separator = entry.indexOf(SIM_ENTRY_SEPARATOR)
            if (separator <= 0) return@mapNotNull null
            val id = entry.substring(0, separator).toIntOrNull()?.takeIf { it >= 0 } ?: return@mapNotNull null
            val uri = entry.substring(separator + 1).trim()
            uri.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()

private fun readSimVibrationOff(prefs: android.content.SharedPreferences): Set<Int> =
    prefs
        .getStringSet(KEY_SIM_VIBRATION_OFF, emptySet())
        .orEmpty()
        .mapNotNull { value -> value.toIntOrNull()?.takeIf { it >= 0 } }
        .toSet()

/** Неизвестное значение (старая версия, правка вручную) откатывается к умолчанию. */
private inline fun <reified E : Enum<E>> readEnum(
    prefs: android.content.SharedPreferences,
    key: String,
    default: E,
): E {
    val stored = prefs.getString(key, null)
    return enumValues<E>().firstOrNull { it.name == stored } ?: default
}

private const val PREFS_NAME = "settings"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_DYNAMIC_COLOR = "dynamic_color"
private const val KEY_AMOLED_BLACK = "amoled_black"
private const val KEY_ACCENT_COLOR = "accent_color"
private const val KEY_NOTIFICATIONS = "notifications_enabled"
private const val KEY_DEFAULT_SIM = "default_sim_id"
private const val KEY_APP_LANGUAGE = "app_language"
private const val KEY_SWIPE_START = "swipe_start_action"
private const val KEY_SWIPE_END = "swipe_end_action"
private const val KEY_UNREAD_REMINDER_MINUTES = "unread_reminder_minutes"
private const val KEY_CHAT_TEXT_SIZE = "chat_text_size"
private const val KEY_RETENTION_DAYS = "retention_days"
private const val KEY_AUTO_DELETE_OTP = "auto_delete_otp"
private const val KEY_AUTO_BACKUP_INTERVAL_DAYS = "auto_backup_interval_days"
private const val KEY_AUTO_BACKUP_FOLDER = "auto_backup_folder_uri"
private const val KEY_AUTO_BACKUP_LAST_AT = "auto_backup_last_at_millis"
private const val KEY_AUTO_BACKUP_PASSWORD = "auto_backup_password"
private const val KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled"
private const val KEY_QUIET_HOURS_START = "quiet_hours_start_minutes"
private const val KEY_QUIET_HOURS_END = "quiet_hours_end_minutes"
private const val KEY_QUIET_HOURS_WEEKEND_ENABLED = "quiet_hours_weekend_enabled"
private const val KEY_QUIET_HOURS_WEEKEND_START = "quiet_hours_weekend_start_minutes"
private const val KEY_QUIET_HOURS_WEEKEND_END = "quiet_hours_weekend_end_minutes"
private const val KEY_QUIET_HOURS_SKIP_IMPORTANT = "quiet_hours_skip_important"
private const val KEY_AUTO_BACKUP_LAST_FAILED_AT = "auto_backup_last_failed_at_millis"
private const val KEY_AUTO_BACKUP_LAST_BYTES = "auto_backup_last_bytes"
private const val KEY_MMS_QUALITY = "mms_quality"
private const val KEY_AUTO_COMPRESS_OLD_MMS_PHOTOS = "auto_compress_old_mms_photos"
private const val KEY_AUTO_REPLY_ENABLED = "auto_reply_enabled"
private const val KEY_AUTO_RETRY_FAILED = "auto_retry_failed"
private const val KEY_AUTO_REPLY_TEXT = "auto_reply_text"
private const val KEY_AUTO_REPLY_START = "auto_reply_start_minutes"
private const val KEY_AUTO_REPLY_END = "auto_reply_end_minutes"
private const val KEY_AUTO_REPLY_CONTACTS_ONLY = "auto_reply_contacts_only"
private const val KEY_SIGNATURE_ENABLED = "signature_enabled"
private const val KEY_SIGNATURE_TEXT = "signature_text"
private const val KEY_SIM_SOUND_URIS = "sim_sound_uris"
private const val KEY_SIM_VIBRATION_OFF = "sim_vibration_off"
private const val SIM_ENTRY_SEPARATOR = "|"
private const val NO_SIM = -1
