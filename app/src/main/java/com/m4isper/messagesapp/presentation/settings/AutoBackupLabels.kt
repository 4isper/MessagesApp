package com.m4isper.messagesapp.presentation.settings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AutoBackup
import com.m4isper.messagesapp.domain.model.AutoBackupOutcome

/** Подпись интервала автобэкапа в строке настроек и листе выбора. */
@Composable
internal fun autoBackupLabel(days: Int): String =
    when (days) {
        AutoBackup.DAILY -> stringResource(R.string.settings_auto_backup_daily)
        AutoBackup.WEEKLY -> stringResource(R.string.settings_auto_backup_weekly)
        AutoBackup.MONTHLY -> stringResource(R.string.settings_auto_backup_monthly)
        else -> stringResource(R.string.settings_auto_backup_off)
    }

/** Имя папки из tree-URI SAF: `primary:Download/Backups` → «Backups». */
@Composable
internal fun autoBackupFolderLabel(uri: String): String {
    if (uri.isBlank()) return stringResource(R.string.settings_auto_backup_folder_none)
    val decoded = Uri.decode(Uri.parse(uri).lastPathSegment.orEmpty())
    val path = decoded.substringAfter(':', decoded).trim('/')
    return path.substringAfterLast('/').ifBlank { path.ifBlank { decoded } }
}

/** Итог ручной копии в тосте на экране настроек. */
internal fun showAutoBackupResult(
    context: Context,
    outcome: AutoBackupOutcome,
) {
    val message =
        when (outcome) {
            is AutoBackupOutcome.Saved -> context.getString(R.string.auto_backup_saved, outcome.fileName)
            AutoBackupOutcome.Failed -> context.getString(R.string.auto_backup_failed)
            AutoBackupOutcome.Disabled -> context.getString(R.string.auto_backup_no_folder)
            AutoBackupOutcome.NotDue -> context.getString(R.string.auto_backup_not_due)
        }
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}
