package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.repository.SecurityStore
import kotlinx.coroutines.flow.Flow

class ObserveSecurityUseCase(
    private val store: SecurityStore,
) {
    operator fun invoke(): Flow<AppSecurity> = store.observeSecurity()
}
