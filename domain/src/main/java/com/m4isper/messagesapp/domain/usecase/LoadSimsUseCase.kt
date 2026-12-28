package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.repository.SimRepository

class LoadSimsUseCase(
    private val repository: SimRepository,
) {
    suspend operator fun invoke(): List<SimInfo> = repository.activeSims()
}
