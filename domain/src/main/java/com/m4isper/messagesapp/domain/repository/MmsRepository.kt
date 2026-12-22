package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.DownloadedMms
import com.m4isper.messagesapp.domain.model.MmsNotification

/** Приём MMS: разбор WAP-push, системная загрузка и сохранение в провайдер. */
interface MmsRepository {
    /** Разбирает PDU WAP-push уведомления; null — повреждённый PDU или не тот тип. */
    fun parseNotification(pdu: ByteArray): MmsNotification?

    /**
     * Запускает загрузку через системный MmsService (без INTERNET в приложении).
     * Возвращает id запроса или null, если уведомление просрочено или запуск не удался.
     */
    suspend fun startDownload(notification: MmsNotification): String?

    /** Повторяет ранее запущенную загрузку по id; false — запрос уже неактуален. */
    suspend fun retryDownload(requestId: String): Boolean

    /** Успешный ответ: разбирает скачанный PDU и сохраняет MMS в провайдер; null — ошибка. */
    suspend fun completeDownload(requestId: String): DownloadedMms?

    /**
     * Неуспешный ответ MmsService: true — запрос оставлен и его стоит повторить
     * позже; false — повторы исчерпаны или ошибка постоянная (запрос удалён).
     */
    suspend fun failDownload(
        requestId: String,
        errorCode: Int,
    ): Boolean

    /**
     * WAP-push с отчётом о доставке/прочтении отправленной MMS: находит строку по
     * Message-ID и сохраняет состояние. false — не отчёт или строка не найдена.
     */
    suspend fun handleReport(pdu: ByteArray): Boolean
}
