package com.m4isper.messagesapp.presentation.chat.components

/** Сообщение, на которое пользователь отвечает: имя автора и начало текста. */
data class ReplyPreview(
    val sender: String,
    val text: String,
)
