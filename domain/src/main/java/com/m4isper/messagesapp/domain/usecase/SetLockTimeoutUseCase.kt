package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.LockTimeout
import com.m4isper.messagesapp.domain.repository.SecurityStore

/** Меняет таймаут автоблокировки; неизвестные значения сводятся к «сразу». */
class SetLockTimeoutUseCase(
    private val store: SecurityStore,
) {
    suspend operator fun invoke(seconds: Int) = store.setLockTimeout(LockTimeout.normalize(seconds))
}
