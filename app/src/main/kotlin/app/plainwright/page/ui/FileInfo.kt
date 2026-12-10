package app.plainwright.page.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.plainwright.page.PageWrightApp
import app.plainwright.page.R
import app.plainwright.page.model.fileSizeLabel

/** Name, size and pages of a file, from Home or the reader. */
@Composable
fun FileInfoDialog(name: String, size: Long?, pageCount: Int?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.file_info)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoLine(stringResource(R.string.info_name), name)
                InfoLine(stringResource(R.string.info_size), fileSizeLabel(size) ?: stringResource(R.string.unknown))
                InfoLine(
                    stringResource(R.string.info_pages),
                    pageCount?.let { pluralStringResource(R.plurals.pages, it, it) } ?: stringResource(R.string.unknown),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Android's share sheet for one file. Does nothing if no app can take it. */
fun shareFile(context: Context, uri: Uri, name: String) {
    val files = (context.applicationContext as PageWrightApp).files
    try {
        context.startActivity(files.shareIntent(uri, name))
    } catch (_: ActivityNotFoundException) {
        // No app to share with.
    }
}
