package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SimRepository

/** Системная SIM для SMS — для подписи режима «SIM по умолчанию». */
class LoadSystemDefaultSimUseCase(
    private val repository: SimRepository,
) {
    suspend operator fun invoke(): Int? = repository.defaultSmsSimId()
}
