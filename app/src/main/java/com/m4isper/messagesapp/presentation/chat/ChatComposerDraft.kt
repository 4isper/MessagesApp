package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.mms.MmsLimits
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.usecase.LoadMmsAttachmentUseCase
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Состояние черновика композера: текст, вложения MMS и тема. Держит лимиты
 * вложений в одном месте, чтобы ViewModel не разрасталась.
 */
internal class ChatComposerDraft(
    private val loadAttachment: LoadMmsAttachmentUseCase,
    private val quality: () -> MmsQuality = { MmsQuality.STANDARD },
) {
    val draft = MutableStateFlow("")
    val attachments = MutableStateFlow<List<MmsAttachmentDraft>>(emptyList())
    val isAttaching = MutableStateFlow(false)
    val subject = MutableStateFlow("")
    val subjectVisible = MutableStateFlow(false)

    fun setDraft(value: String) {
        draft.value = value
    }

    /** Заполненная тема оставляет поле видимым и включает MMS-режим. */
    fun setSubject(value: String) {
        subject.value = value
        if (value.isNotBlank()) subjectVisible.value = true
    }

    fun showSubject() {
        subjectVisible.value = true
    }

    fun hideSubject() {
        subject.value = ""
        subjectVisible.value = false
    }

    fun removeAttachment(index: Int) {
        attachments.value = attachments.value.filterIndexed { position, _ -> position != index }
    }

    /**
     * Догружает выбранные файлы в черновик. Если за время загрузки диалог
     * сменился ([stillOpen] == false), результат отбрасывается.
     */
    suspend fun loadAttachments(
        uris: List<String>,
        durationSeconds: Int? = null,
        stillOpen: () -> Boolean,
    ): AttachmentRejectReason? {
        isAttaching.value = true
        val loaded = attachments.value.toMutableList()
        var rejected: AttachmentRejectReason? = null
        for (uri in uris) {
            rejected = addOne(uri, loaded, rejected, durationSeconds)
        }
        val outcome =
            if (stillOpen()) {
                attachments.value = loaded
                rejected
            } else {
                null
            }
        isAttaching.value = false
        return outcome
    }

    private suspend fun addOne(
        uri: String,
        loaded: MutableList<MmsAttachmentDraft>,
        alreadyRejected: AttachmentRejectReason?,
        durationSeconds: Int?,
    ): AttachmentRejectReason? {
        if (loaded.size >= MmsLimits.MAX_ATTACHMENTS) {
            return alreadyRejected ?: AttachmentRejectReason.TOO_MANY
        }
        val failure =
            when (val result = loadAttachment(uri, quality())) {
                is MmsAttachmentLoad.Loaded ->
                    addIfFits(result.attachment.copy(durationSeconds = durationSeconds), loaded)
                MmsAttachmentLoad.TooLarge -> AttachmentRejectReason.TOO_LARGE
                MmsAttachmentLoad.Failed -> AttachmentRejectReason.FAILED
            }
        return alreadyRejected ?: failure
    }

    private fun addIfFits(
        attachment: MmsAttachmentDraft,
        loaded: MutableList<MmsAttachmentDraft>,
    ): AttachmentRejectReason? {
        val candidate = loaded + attachment
        val fits = MmsLimits.fits(MmsLimits.payloadBytes(draft.value, candidate))
        if (fits) loaded += attachment
        return if (fits) null else AttachmentRejectReason.TOO_LARGE
    }

    /** Добавляет готовое вложение (например, vCard контакта), соблюдая лимиты MMS. */
    fun addAttachment(attachment: MmsAttachmentDraft): AttachmentRejectReason? {
        val current = attachments.value
        if (current.size >= MmsLimits.MAX_ATTACHMENTS) return AttachmentRejectReason.TOO_MANY
        val loaded = current.toMutableList()
        val rejection = addIfFits(attachment, loaded)
        if (rejection == null) attachments.value = loaded.toList()
        return rejection
    }

    fun clearAll() {
        draft.value = ""
        attachments.value = emptyList()
        subject.value = ""
        subjectVisible.value = false
    }
}
