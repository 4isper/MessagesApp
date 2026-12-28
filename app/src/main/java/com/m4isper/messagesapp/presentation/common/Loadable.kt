package com.m4isper.messagesapp.presentation.common

sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>

    data object Empty : Loadable<Nothing>

    data class Content<T>(
        val data: T,
    ) : Loadable<T>

    data class Error(
        val cause: Throwable? = null,
    ) : Loadable<Nothing>
}
