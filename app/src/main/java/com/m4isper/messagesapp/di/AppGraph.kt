package com.m4isper.messagesapp.di

import android.app.Application
import android.content.Context
import com.m4isper.messagesapp.data.contacts.ContactsLookupDataSource
import com.m4isper.messagesapp.data.retention.RetentionCleaner
import com.m4isper.messagesapp.data.sms.IncomingSmsHandler
import com.m4isper.messagesapp.domain.repository.MmsRepository
import com.m4isper.messagesapp.domain.repository.MmsSender
import com.m4isper.messagesapp.domain.usecase.AutoReplyUseCase
import com.m4isper.messagesapp.domain.usecase.BlockAddressUseCase
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.ForwardIncomingUseCase
import com.m4isper.messagesapp.domain.usecase.IsAddressBlockedUseCase
import com.m4isper.messagesapp.domain.usecase.IsMessageBlockedUseCase
import com.m4isper.messagesapp.domain.usecase.IsSpamMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadMmsAttachmentUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationReadUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationFlagsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveForwardRulesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.PruneOrphanChatDataUseCase
import com.m4isper.messagesapp.domain.usecase.RetryMessageUseCase
import com.m4isper.messagesapp.domain.usecase.RunAutoBackupUseCase
import com.m4isper.messagesapp.domain.usecase.SendMessageUseCase
import com.m4isper.messagesapp.domain.usecase.SendMmsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLanguageUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import com.m4isper.messagesapp.domain.usecase.SetSpamAddressUseCase
import com.m4isper.messagesapp.domain.usecase.ShouldArchiveIncomingUseCase
import com.m4isper.messagesapp.domain.usecase.UpdateScheduledMessageUseCase
import com.m4isper.messagesapp.presentation.incoming.FailedSendAutoRetry
import com.m4isper.messagesapp.presentation.security.AppLockAttempts
import com.m4isper.messagesapp.presentation.security.ChatLockSession
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metrox.viewmodel.ViewModelGraph

@DependencyGraph(AppScope::class)
interface AppGraph :
    ViewModelGraph,
    UseCaseProviders,
    ModerationUseCaseProviders,
    SimUseCaseProviders,
    SettingsUseCaseProviders,
    ConversationToolsUseCaseProviders,
    ConversationStyleUseCaseProviders,
    RetentionUseCaseProviders,
    SearchBackupUseCaseProviders,
    ExportUseCaseProviders,
    StorageUseCaseProviders,
    StarredUseCaseProviders,
    SecurityUseCaseProviders,
    SpamUseCaseProviders,
    AutoBackupUseCaseProviders,
    AutoReplyUseCaseProviders,
    ArchiveRulesUseCaseProviders,
    MaintenanceUseCaseProviders,
    MmsUseCaseProviders,
    SignatureUseCaseProviders,
    ContactUseCaseProviders,
    PinnedUseCaseProviders {
    /** Точки входа Android: приёмник входящих SMS сохраняет их в провайдер. */
    val incomingSmsHandler: IncomingSmsHandler

    /** Имя контакта для заголовка уведомления о входящем SMS. */
    val contactsLookup: ContactsLookupDataSource

    /** Быстрый ответ из уведомления отправляет SMS и помечает диалог прочитанным. */
    val sendMessage: SendMessageUseCase

    /** Будильник отложенной MMS отправляет вложения через системный MmsService. */
    val sendMms: SendMmsUseCase
    val markConversationRead: MarkConversationReadUseCase

    /** История переписки для MessagingStyle-уведомления. */
    val observeMessages: ObserveMessagesUseCase

    /** Список диалогов читают виджет и динамические ярлыки без запуска экранов. */
    val observeConversationList: ObserveConversationListUseCase

    /** Автоответ на входящее SMS, когда он включён и активен по расписанию. */
    val autoReply: AutoReplyUseCase

    /** Избранные сообщения: тихие часы пропускают чаты со звёздочкой. */
    val observeStarredMessages: ObserveStarredMessagesUseCase

    /** Автоповтор упавшей отправки: счётчик попыток, будильник и сброс при успехе. */
    val failedSendAutoRetry: FailedSendAutoRetry

    /** Чистка флагов/оформления/черновиков/выбора SIM для удалённых чатов при старте и из корзины. */
    val pruneOrphanChatData: PruneOrphanChatDataUseCase

    /** Пересылка входящих SMS/MMS по локальным правилам. */
    val forwardIncoming: ForwardIncomingUseCase

    /** Правила пересылки читает приёмник MMS, чтобы решить, грузить ли вложения. */
    val observeForwardRules: ObserveForwardRulesUseCase

    /** Загрузка вложения MMS из провайдера для пересылки входящей MMS с файлами. */
    val loadMmsAttachment: LoadMmsAttachmentUseCase

    /** Тихая архивация входящих по локальным правилам масок и слов. */
    val shouldArchiveIncoming: ShouldArchiveIncomingUseCase

    /** Входящее с заблокированного номера не уведомляет, а новое сообщение возвращает диалог из архива. */
    val isAddressBlocked: IsAddressBlockedUseCase
    val setConversationArchived: SetConversationArchivedUseCase

    /** Заблокированные слова в тексте и закреплённые/беззвучные диалоги для уведомлений. */
    val isMessageBlocked: IsMessageBlockedUseCase

    /** Блокировка номера прямо из уведомления о входящем. */
    val blockAddress: BlockAddressUseCase

    /** Входящее из папки «Спам»: правила и ручные пометки адресов. */
    val isSpamMessage: IsSpamMessageUseCase
    val setSpamAddress: SetSpamAddressUseCase
    val observeConversationFlags: ObserveConversationFlagsUseCase

    /** Повторная отправка упавшего сообщения из уведомления «не отправлено». */
    val retryMessage: RetryMessageUseCase

    /** Защита приложения читается до показа первого экрана, чтобы не мигнуть содержимым. */
    val observeSecurity: ObserveSecurityUseCase

    /** Открытые по PIN закрытые чаты: сеанс сбрасывается, когда приложение снова запирается. */
    val chatLockSession: ChatLockSession

    /** Неудачные попытки PIN: общая пауза после серии ошибок для всех экранов замка. */
    val appLockAttempts: AppLockAttempts

    /** Будильник отложенного SMS снимает запись из локального хранилища после отправки. */
    val cancelScheduledMessage: CancelScheduledMessageUseCase

    /** Повторяющееся SMS после отправки переносится на следующий срок. */
    val updateScheduledMessage: UpdateScheduledMessageUseCase

    /** После перезагрузки будильники отложенных SMS восстанавливаются из хранилища. */
    val observeScheduledMessages: ObserveScheduledMessagesUseCase

    /** Будильник отложенного чата возвращает его в список по истечении срока. */
    val clearConversationSnooze: ClearConversationSnoozeUseCase

    /** Приём MMS: разбор WAP-push и загрузка через системный MmsService. */
    val mmsRepository: MmsRepository

    /** Очистка сообщений по сроку хранения и старых кодов подтверждения. */
    val retentionCleaner: RetentionCleaner

    /** Автобэкап по будильнику: JSON в выбранную пользователем папку SAF. */
    val runAutoBackup: RunAutoBackupUseCase

    /** Отправка MMS: результат из системного MmsService и повтор по будильнику. */
    val mmsSender: MmsSender

    /** Настройки читают активити (тема) и приёмник SMS (уведомления включены?). */
    val observeSettings: ObserveSettingsUseCase

    /** Язык из системной страницы «Язык приложения» синхронизируется в настройки. */
    val setAppLanguage: SetAppLanguageUseCase

    @Provides
    fun provideContext(application: Application): Context = application.applicationContext

    @Provides
    @SingleIn(AppScope::class)
    fun provideAppLockAttempts(): AppLockAttempts = AppLockAttempts()

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides application: Application,
        ): AppGraph
    }
}
