package com.m4isper.messagesapp.presentation.settings

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.BackupImportResult

/** Итог импорта: счётчики добавленных, дублей и пропущенных записей либо «файл не распознан». */
@Composable
fun ImportResultDialog(
    result: BackupImportResult,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_result_title)) },
        text = {
            val summary =
                if (result.recognized) {
                    stringResource(
                        R.string.import_result_summary,
                        result.imported,
                        result.duplicates,
                        result.skipped,
                        result.failed,
                    )
                } else {
                    stringResource(R.string.import_unrecognized)
                }
            val restored =
                if (result.preferencesRestored) {
                    "\n\n" + stringResource(R.string.import_preferences_restored)
                } else {
                    ""
                }
            Text(text = summary + restored)
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("import_result_ok"),
            ) {
                Text(stringResource(R.string.dialog_ok))
            }
        },
        modifier = modifier.testTag("import_result_dialog"),
    )
}
