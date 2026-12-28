package com.m4isper.messagesapp.domain.model

/** Выбор темы оформления: как в системе, всегда светлая или всегда тёмная. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    /** Нужна ли тёмная палитра при текущей системной настройке. */
    fun isDark(systemDark: Boolean): Boolean =
        when (this) {
            SYSTEM -> systemDark
            LIGHT -> false
            DARK -> true
        }
}

/**
 * Пользовательские настройки приложения. Хранятся только на устройстве;
 * значения по умолчанию совпадают с поведением без настроек.
 */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    /** Чистый чёрный фон вместо тёмно-серого в тёмной теме (AMOLED). */
    val amoledBlack: Boolean = false,
    /** Акцентная палитра брендовой темы, когда динамические цвета выключены. */
    val accentColor: AccentColor = AccentColor.TEAL,
    val notificationsEnabled: Boolean = true,
    val defaultSimId: Int? = null,
    /** BCP-47 тег выбранного языка или пусто, когда язык берётся из системы. */
    val appLanguage: String = "",
    /** Действие свайпа от начала строки (в LTR — вправо). */
    val swipeStartAction: SwipeAction = SwipeAction.DEFAULT_START,
    /** Действие свайпа от конца строки (в LTR — влево). */
    val swipeEndAction: SwipeAction = SwipeAction.DEFAULT_END,
    /** Через сколько минут напоминать о непрочитанном; 0 — не напоминать. */
    val unreadReminderMinutes: Int = UnreadReminder.DEFAULT_MINUTES,
    /** Размер текста сообщений в чате. */
    val chatTextSize: ChatTextSize = ChatTextSize.NORMAL,
    /** Срок хранения сообщений в днях; 0 — бессрочно. */
    val retentionDays: Int = Retention.OFF,
    /** Автоматически удалять входящие SMS с кодами подтверждения старше суток. */
    val autoDeleteOtp: Boolean = false,
    /** Интервал автобэкапа в днях из [AutoBackup.INTERVAL_OPTIONS]; 0 — выключен. */
    val autoBackupIntervalDays: Int = AutoBackup.OFF,
    /** Папка SAF для автокопий; пусто — папка ещё не выбрана. */
    val autoBackupFolderUri: String = "",
    /** Когда последний раз удалось сохранить автокопию; 0 — копий ещё не было. */
    val autoBackupLastAtMillis: Long = 0L,
    /** Пароль шифрования автокопий; пусто — копии пишутся обычным JSON. */
    val autoBackupPassword: String = "",
    /** Когда последняя попытка автобэкапа не удалась; 0 — после последней удачи сбоев не было. */
    val autoBackupLastFailedAtMillis: Long = 0L,
    /** Размер последней удачной автокопии в байтах; 0 — ещё не сохраняли. */
    val autoBackupLastBytes: Long = 0L,
    /** Тихие часы: не звонить и не вибрировать входящими в заданном окне. */
    val quietHoursEnabled: Boolean = false,
    /** Начало тихих часов в минутах от полуночи. */
    val quietHoursStartMinutes: Int = QuietHours.DEFAULT_START_MINUTES,
    /** Окончание тихих часов в минутах от полуночи. */
    val quietHoursEndMinutes: Int = QuietHours.DEFAULT_END_MINUTES,
    /** Отдельное окно тихих часов на субботе и воскресенье. */
    val quietHoursWeekendEnabled: Boolean = false,
    /** Начало окна тихих часов на выходных в минутах от полуночи. */
    val quietHoursWeekendStartMinutes: Int = QuietHours.DEFAULT_WEEKEND_START_MINUTES,
    /** Окончание окна тихих часов на выходных в минутах от полуночи. */
    val quietHoursWeekendEndMinutes: Int = QuietHours.DEFAULT_WEEKEND_END_MINUTES,
    /** Закреплённые и избранные чаты звучат даже в тихие часы. */
    val quietHoursSkipImportant: Boolean = false,
    /** Пресет сжатия фото при добавлении в исходящую MMS. */
    val mmsQuality: MmsQuality = MmsQuality.STANDARD,
    /** Раз в сутки пережимать фото MMS старше 30 дней выбранным пресетом качества. */
    val autoCompressOldMmsPhotos: Boolean = false,
    /** Автоматически повторять отправку упавших SMS и MMS (до трёх попыток). */
    val autoRetryFailed: Boolean = true,
    /** Автоответ на входящие SMS, пока включён и идёт окно расписания. */
    val autoReplyEnabled: Boolean = false,
    /** Текст автоответа; пустой — автоответ не отправляется. */
    val autoReplyText: String = "",
    /** Начало окна автоответа в минутах от полуночи; равно окончанию — круглосуточно. */
    val autoReplyStartMinutes: Int = 0,
    /** Окончание окна автоответа в минутах от полуночи. */
    val autoReplyEndMinutes: Int = 0,
    /** Отвечать автоответом только отправителям из контактов. */
    val autoReplyContactsOnly: Boolean = false,
    /** Добавлять подпись к исходящим SMS и MMS. */
    val signatureEnabled: Boolean = false,
    /** Текст подписи; пустой — подпись не дописывается. */
    val signatureText: String = "",
    /** Свой звук уведомлений для входящих на SIM; ключ — subscriptionId. */
    val simSoundUris: Map<Int, String> = emptyMap(),
    /** Входящие на эти SIM приходят без вибрации. */
    val simVibrationOff: Set<Int> = emptySet(),
)
