package com.m4isper.messagesapp.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.AutoBackupOutcome
import com.m4isper.messagesapp.domain.model.BackupImportResult
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.usecase.AddTemplateUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.ChangeAppLockPinUseCase
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveBlockedKeywordsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveTemplatesUseCase
import com.m4isper.messagesapp.domain.usecase.RemoveTemplateUseCase
import com.m4isper.messagesapp.domain.usecase.RunAutoBackupUseCase
import com.m4isper.messagesapp.domain.usecase.SetAccentColorUseCase
import com.m4isper.messagesapp.domain.usecase.SetAmoledBlackUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockBiometricsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupFolderUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupIntervalUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupPasswordUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoCompressOldMmsPhotosUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoDeleteOtpUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoReplyUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoRetryFailedUseCase
import com.m4isper.messagesapp.domain.usecase.SetBlockedKeywordsUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatTextSizeUseCase
import com.m4isper.messagesapp.domain.usecase.SetDefaultSimIdUseCase
import com.m4isper.messagesapp.domain.usecase.SetDynamicColorUseCase
import com.m4isper.messagesapp.domain.usecase.SetHideNotificationPreviewsUseCase
import com.m4isper.messagesapp.domain.usecase.SetLockTimeoutUseCase
import com.m4isper.messagesapp.domain.usecase.SetMmsQualityUseCase
import com.m4isper.messagesapp.domain.usecase.SetNotificationsEnabledUseCase
import com.m4isper.messagesapp.domain.usecase.SetQuietHoursUseCase
import com.m4isper.messagesapp.domain.usecase.SetRetentionDaysUseCase
import com.m4isper.messagesapp.domain.usecase.SetSecureWindowUseCase
import com.m4isper.messagesapp.domain.usecase.SetSignatureUseCase
import com.m4isper.messagesapp.domain.usecase.SetSimNotificationUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeEndActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeStartActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetThemeModeUseCase
import com.m4isper.messagesapp.domain.usecase.SetUnreadReminderMinutesUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val sims: List<SimInfo> = emptyList(),
    val security: AppSecurity = AppSecurity(),
    val templates: List<MessageTemplate> = emptyList(),
    val blockedKeywords: Set<String> = emptySet(),
)

@Suppress("TooManyFunctions") // Осознанно: у экрана настроек своя функция на каждую настройку.
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class SettingsViewModel(
    observeSettings: ObserveSettingsUseCase,
    observeSecurity: ObserveSecurityUseCase,
    observeTemplates: ObserveTemplatesUseCase,
    observeBlockedKeywords: ObserveBlockedKeywordsUseCase,
    private val setAppLockUseCase: SetAppLockUseCase,
    private val setSecureWindowUseCase: SetSecureWindowUseCase,
    private val setAppLockBiometricsUseCase: SetAppLockBiometricsUseCase,
    private val changeAppLockPinUseCase: ChangeAppLockPinUseCase,
    private val setLockTimeoutUseCase: SetLockTimeoutUseCase,
    private val setHideNotificationPreviewsUseCase: SetHideNotificationPreviewsUseCase,
    private val setUnreadReminderMinutesUseCase: SetUnreadReminderMinutesUseCase,
    private val setQuietHoursUseCase: SetQuietHoursUseCase,
    private val setAutoReplyUseCase: SetAutoReplyUseCase,
    private val setAutoRetryFailedUseCase: SetAutoRetryFailedUseCase,
    private val setSignatureUseCase: SetSignatureUseCase,
    private val setSimNotificationUseCase: SetSimNotificationUseCase,
    private val addTemplateUseCase: AddTemplateUseCase,
    private val removeTemplateUseCase: RemoveTemplateUseCase,
    private val setBlockedKeywordsUseCase: SetBlockedKeywordsUseCase,
    private val buildBackupJsonUseCase: BuildBackupJsonUseCase,
    private val importBackupUseCase: ImportBackupUseCase,
    loadSims: LoadSimsUseCase,
    private val setThemeModeUseCase: SetThemeModeUseCase,
    private val setDynamicColorUseCase: SetDynamicColorUseCase,
    private val setAmoledBlackUseCase: SetAmoledBlackUseCase,
    private val setAccentColorUseCase: SetAccentColorUseCase,
    private val setNotificationsEnabledUseCase: SetNotificationsEnabledUseCase,
    private val setDefaultSimIdUseCase: SetDefaultSimIdUseCase,
    private val setSwipeStartActionUseCase: SetSwipeStartActionUseCase,
    private val setSwipeEndActionUseCase: SetSwipeEndActionUseCase,
    private val setChatTextSizeUseCase: SetChatTextSizeUseCase,
    private val setMmsQualityUseCase: SetMmsQualityUseCase,
    private val setAutoCompressOldMmsPhotosUseCase: SetAutoCompressOldMmsPhotosUseCase,
    private val setRetentionDaysUseCase: SetRetentionDaysUseCase,
    private val setAutoDeleteOtpUseCase: SetAutoDeleteOtpUseCase,
    private val setAutoBackupIntervalUseCase: SetAutoBackupIntervalUseCase,
    private val setAutoBackupFolderUseCase: SetAutoBackupFolderUseCase,
    private val setAutoBackupPasswordUseCase: SetAutoBackupPasswordUseCase,
    private val runAutoBackupUseCase: RunAutoBackupUseCase,
) : ViewModel() {
    private val sims = MutableStateFlow<List<SimInfo>>(emptyList())
    private val importResultFlow = MutableStateFlow<BackupImportResult?>(null)

    /** Итог последнего импорта: экран показывает диалог и сбрасывает его после закрытия. */
    val importResult: StateFlow<BackupImportResult?> get() = importResultFlow

    val uiState: StateFlow<SettingsUiState> =
        combine(
            observeSettings(),
            sims,
            observeSecurity(),
            observeTemplates(),
            observeBlockedKeywords(),
        ) { settings, availableSims, security, templates, keywords ->
            SettingsUiState(
                settings = settings,
                sims = availableSims,
                security = security,
                templates = templates,
                blockedKeywords = keywords,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SettingsUiState(),
        )

    init {
        viewModelScope.launch { sims.value = loadSims() }
    }

    fun chooseTheme(mode: ThemeMode) {
        viewModelScope.launch { setThemeModeUseCase(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { setDynamicColorUseCase(enabled) }
    }

    /** Чистый чёрный фон (AMOLED) в тёмной теме. */
    fun setAmoledBlack(enabled: Boolean) {
        viewModelScope.launch { setAmoledBlackUseCase(enabled) }
    }

    /** Акцентная палитра брендовой темы. */
    fun setAccentColor(color: AccentColor) {
        viewModelScope.launch { setAccentColorUseCase(color) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { setNotificationsEnabledUseCase(enabled) }
    }

    fun chooseDefaultSim(subscriptionId: Int?) {
        viewModelScope.launch { setDefaultSimIdUseCase(subscriptionId) }
    }

    /** Действие свайпа от начала строки: архив, удаление, блокировка, прочтение или «нет действия». */
    fun onSwipeStartSelected(action: SwipeAction) {
        viewModelScope.launch { setSwipeStartActionUseCase(action) }
    }

    /** Действие свайпа от конца строки. */
    fun onSwipeEndSelected(action: SwipeAction) {
        viewModelScope.launch { setSwipeEndActionUseCase(action) }
    }

    fun enableAppLock(pin: String) {
        viewModelScope.launch { setAppLockUseCase(enabled = true, pin = pin) }
    }

    fun disableAppLock() {
        viewModelScope.launch { setAppLockUseCase(enabled = false) }
    }

    fun setSecureWindow(enabled: Boolean) {
        viewModelScope.launch { setSecureWindowUseCase(enabled) }
    }

    fun setAppLockBiometrics(enabled: Boolean) {
        viewModelScope.launch { setAppLockBiometricsUseCase(enabled) }
    }

    fun setLockTimeout(seconds: Int) {
        viewModelScope.launch { setLockTimeoutUseCase(seconds) }
    }

    fun setHideNotificationPreviews(enabled: Boolean) {
        viewModelScope.launch { setHideNotificationPreviewsUseCase(enabled) }
    }

    fun changeAppLockPin(
        currentPin: String,
        newPin: String,
    ) {
        viewModelScope.launch { changeAppLockPinUseCase(currentPin, newPin) }
    }

    fun setUnreadReminderMinutes(minutes: Int) {
        viewModelScope.launch { setUnreadReminderMinutesUseCase(minutes) }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch { setQuietHoursUseCase.setEnabled(enabled) }
    }

    fun setQuietHoursStart(minutes: Int) {
        viewModelScope.launch { setQuietHoursUseCase.setStart(minutes) }
    }

    fun setQuietHoursEnd(minutes: Int) {
        viewModelScope.launch { setQuietHoursUseCase.setEnd(minutes) }
    }

    fun setQuietHoursWeekendEnabled(enabled: Boolean) {
        viewModelScope.launch { setQuietHoursUseCase.setWeekendEnabled(enabled) }
    }

    fun setQuietHoursWeekendStart(minutes: Int) {
        viewModelScope.launch { setQuietHoursUseCase.setWeekendStart(minutes) }
    }

    fun setQuietHoursWeekendEnd(minutes: Int) {
        viewModelScope.launch { setQuietHoursUseCase.setWeekendEnd(minutes) }
    }

    fun setQuietHoursSkipImportant(enabled: Boolean) {
        viewModelScope.launch { setQuietHoursUseCase.setSkipImportant(enabled) }
    }

    fun setAutoReplyEnabled(enabled: Boolean) {
        viewModelScope.launch { setAutoReplyUseCase.setEnabled(enabled) }
    }

    /** Автоматический повтор отправки упавших SMS и MMS. */
    fun setAutoRetryFailed(enabled: Boolean) {
        viewModelScope.launch { setAutoRetryFailedUseCase(enabled) }
    }

    fun setAutoReplyText(text: String) {
        viewModelScope.launch { setAutoReplyUseCase.setText(text) }
    }

    fun setAutoReplyStart(minutes: Int) {
        viewModelScope.launch { setAutoReplyUseCase.setStart(minutes) }
    }

    fun setAutoReplyEnd(minutes: Int) {
        viewModelScope.launch { setAutoReplyUseCase.setEnd(minutes) }
    }

    fun setAutoReplyContactsOnly(enabled: Boolean) {
        viewModelScope.launch { setAutoReplyUseCase.setContactsOnly(enabled) }
    }

    /** Подпись исходящих SMS и MMS. */
    fun setSignatureEnabled(enabled: Boolean) {
        viewModelScope.launch { setSignatureUseCase.setEnabled(enabled) }
    }

    fun setSignatureText(text: String) {
        viewModelScope.launch { setSignatureUseCase.setText(text) }
    }

    /** Свой звук уведомлений для входящих на SIM; `null` возвращает звук по умолчанию. */
    fun setSimSound(
        subscriptionId: Int,
        uri: String?,
    ) {
        viewModelScope.launch { setSimNotificationUseCase.setSoundUri(subscriptionId, uri) }
    }

    /** Вибрация уведомлений для входящих на SIM. */
    fun setSimVibration(
        subscriptionId: Int,
        enabled: Boolean,
    ) {
        viewModelScope.launch { setSimNotificationUseCase.setVibration(subscriptionId, enabled) }
    }

    fun setChatTextSize(size: ChatTextSize) {
        viewModelScope.launch { setChatTextSizeUseCase(size) }
    }

    fun setMmsQuality(quality: MmsQuality) {
        viewModelScope.launch { setMmsQualityUseCase(quality) }
    }

    /** Автоматическое ежедневное сжатие фото MMS старше 30 дней. */
    fun setAutoCompressOldMmsPhotos(enabled: Boolean) {
        viewModelScope.launch { setAutoCompressOldMmsPhotosUseCase(enabled) }
    }

    fun setRetentionDays(days: Int) {
        viewModelScope.launch { setRetentionDaysUseCase(days) }
    }

    fun setAutoDeleteOtp(enabled: Boolean) {
        viewModelScope.launch { setAutoDeleteOtpUseCase(enabled) }
    }

    fun setAutoBackupInterval(days: Int) {
        viewModelScope.launch { setAutoBackupIntervalUseCase(days) }
    }

    fun setAutoBackupFolder(uri: String) {
        viewModelScope.launch { setAutoBackupFolderUseCase(uri) }
    }

    fun setAutoBackupPassword(password: String) {
        viewModelScope.launch { setAutoBackupPasswordUseCase(password) }
    }

    /** Ручная копия сейчас, даже если срок ещё не подошёл; экран показывает итог тостом. */
    suspend fun runAutoBackupNow(): AutoBackupOutcome = runAutoBackupUseCase(force = true)

    fun addTemplate(
        text: String,
        category: String = "",
    ) {
        viewModelScope.launch { addTemplateUseCase(text, category) }
    }

    fun removeTemplate(id: String) {
        viewModelScope.launch { removeTemplateUseCase(id) }
    }

    fun addBlockedWord(word: String) {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { setBlockedKeywordsUseCase(uiState.value.blockedKeywords + trimmed) }
    }

    fun removeBlockedWord(word: String) {
        viewModelScope.launch { setBlockedKeywordsUseCase(uiState.value.blockedKeywords - word) }
    }

    suspend fun backupJson(): String = buildBackupJsonUseCase()

    fun importBackup(
        content: String,
        password: String? = null,
    ) {
        viewModelScope.launch { importResultFlow.value = importBackupUseCase(content, password) }
    }

    fun clearImportResult() {
        importResultFlow.value = null
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
