package app.plainwright.page.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.plainwright.page.PageWrightApp
import app.plainwright.page.model.copyName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Save a copy": Android's own Save screen, where the person picks a folder (Downloads, Documents, a memory card,
 * a cloud drive app) and a name, then PageWright copies the PDF there. Useful for files that came from email or
 * chat, which those apps may take back later. No storage permission is needed: the Save screen hands PageWright
 * the new file, and nothing else.
 *
 * Returns the function to call with the file to copy and its name. [onDone] gets the name and whether it worked.
 */
@Composable
fun rememberSaveCopy(onDone: (name: String, saved: Boolean) -> Unit): (source: Uri, name: String) -> Unit {
    val files = (LocalContext.current.applicationContext as PageWrightApp).files
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDone)
    // Kept across the Save screen, which may outlive this screen if Android needs the memory meanwhile.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingName by rememberSaveable { mutableStateOf("") }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PDF)) { target ->
        val source = pending?.let(Uri::parse)
        val name = pendingName
        pending = null
        if (target != null && source != null) {
            scope.launch {
                // Leaving the screen mid-copy mustn't leave half a file behind.
                val saved = withContext(NonCancellable + Dispatchers.IO) { files.copy(source, target) }
                done(name, saved)
            }
        }
    }

    return { source, name ->
        pending = source.toString()
        pendingName = name
        try {
            save.launch(copyName(name))
        } catch (_: ActivityNotFoundException) {
            pending = null
            done(name, false)
        }
    }
}

private const val PDF = "application/pdf"
