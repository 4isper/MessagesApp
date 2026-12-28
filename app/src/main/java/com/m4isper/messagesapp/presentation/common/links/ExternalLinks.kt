package com.m4isper.messagesapp.presentation.common.links

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.net.toUri
import com.m4isper.messagesapp.R

/** Письмо разработчику в почтовом приложении: адрес подставлен, отправку подтверждает пользователь. */
internal fun openEmail(
    context: Context,
    address: String,
) {
    val intent =
        Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.fromParts("mailto", address, null)
        }
    launch(context, intent, R.string.email_failed)
}

/** Внешняя ссылка в браузере; схему подставляем, если в строке её забыли. */
internal fun openWebsite(
    context: Context,
    url: String,
) {
    val intent = Intent(Intent.ACTION_VIEW, normalizeWebsiteUrl(url).toUri())
    launch(context, intent, R.string.website_failed)
}

internal fun normalizeWebsiteUrl(url: String): String = if (url.contains("://")) url else "https://$url"

private fun launch(
    context: Context,
    intent: Intent,
    @StringRes failureRes: Int,
) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "No activity to handle ${intent.action}", e)
        Toast.makeText(context, context.getString(failureRes), Toast.LENGTH_SHORT).show()
    }
}

private const val TAG = "ExternalLinks"
