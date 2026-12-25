package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.usecase.BuildHtmlExportUseCase
import dev.zacsweers.metro.Provides

// HTML-экспорт переписок: отдельная группа, чтобы не превышать лимит функций провайдеров.
interface ExportUseCaseProviders {
    @Provides
    fun provideBuildHtmlExportUseCase(repository: ConversationRepository): BuildHtmlExportUseCase =
        BuildHtmlExportUseCase(repository)
}
