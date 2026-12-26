package app.plainwright.page.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.page.PageWrightApp
import app.plainwright.page.R
import app.plainwright.page.fill.saveFilledCopy
import app.plainwright.page.make.MakeProblem
import app.plainwright.page.make.MakeViewModel
import app.plainwright.page.make.Paper
import app.plainwright.page.make.PrintPdf
import app.plainwright.page.make.ShrinkLevel
import app.plainwright.page.model.fileSizeLabel
import kotlinx.coroutines.launch
import java.io.File

private const val PDF = "application/pdf"
private const val MAX_PHOTOS = 100

/**
 * Everything [MakeViewModel] needs on screen: a box while it works, the sizes of a smaller copy, Android's Save and print
 * screens, and a line when something can't be done. [onSaved] gets a new PDF once it is saved.
 */
@Composable
fun MakeHost(vm: MakeViewModel, snackbar: SnackbarHostState, onSaved: (Uri) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val app = LocalContext.current.applicationContext as PageWrightApp
    val activity = LocalActivity.current
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    // The new PDF waiting for Android's Save screen, kept in case Android stops PageWright meanwhile.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PDF)) { target ->
        val path = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (target == null) return@rememberLauncherForActivityResult
        scope.launch {
            if (saveFilledCopy(app, File(path), target)) onSaved(target) else snackbar.showSnackbar(res.getString(R.string.copy_failed))
        }
    }

    fun save(file: File, name: String) {
        pending = file.path
        vm.handled()
        try {
            create.launch(name)
        } catch (_: ActivityNotFoundException) {
            pending = null
            scope.launch { snackbar.showSnackbar(res.getString(R.string.copy_failed)) }
        }
    }

    // Photos go straight on to the Save screen, unless some couldn't be read: then it says so first.
    val made = state.made
    LaunchedEffect(made) { if (made != null && made.before == null && made.leftOut == 0) save(made.file, made.name) }

    val print = state.print
    LaunchedEffect(print) {
        if (print == null) return@LaunchedEffect
        vm.handled()
        if (activity == null || !PrintPdf.print(activity, print.file, print.name, print.pages)) {
            snackbar.showSnackbar(res.getString(R.string.cant_print))
        }
    }

    val problem = state.problem
    LaunchedEffect(problem) {
        if (problem == null) return@LaunchedEffect
        vm.handled()
        // Not in this effect, which ends as soon as the problem is dealt with.
        scope.launch {
            snackbar.showSnackbar(
                res.getString(
                    when (problem) {
                        MakeProblem.UNREACHABLE -> R.string.fill_unreachable
                        MakeProblem.UNREADABLE -> R.string.fill_unreadable
                        MakeProblem.LOCKED -> R.string.shrink_locked
                        MakeProblem.ALREADY_SMALL -> R.string.shrink_already_small
                        MakeProblem.NO_PHOTOS -> R.string.photos_unreadable
                        MakeProblem.CANT_PRINT -> R.string.cant_print_locked
                        MakeProblem.NO_PICTURES -> R.string.pictures_failed
                    },
                ),
                duration = SnackbarDuration.Long,
            )
        }
    }

    val pictures = state.pictures
    LaunchedEffect(pictures) {
        if (pictures == null) return@LaunchedEffect
        vm.handled()
        scope.launch { snackbar.showSnackbar(res.getQuantityString(R.plurals.pictures_saved, pictures, pictures), duration = SnackbarDuration.Long) }
    }

    state.password?.let { wanted ->
        // A new question, such as after a wrong password, starts with an empty box.
        key(wanted) { PasswordDialog(wanted.name, wanted.ask, onUnlock = vm::unlock, onCancel = vm::cancel) }
    }
    state.newPassword?.let { name -> NewPasswordDialog(name, onLock = vm::setPassword, onCancel = vm::cancel) }

    if (state.busy) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = { TextButton(onClick = vm::cancel) { Text(stringResource(R.string.cancel)) } },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    CircularProgressIndicator()
                    Text(
                        if (state.total > 1) stringResource(R.string.photos_progress, state.done, state.total) else stringResource(R.string.working),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            },
        )
    }

    if (made != null && (made.before != null || made.leftOut > 0)) {
        AlertDialog(
            onDismissRequest = vm::handled,
            title = { Text(stringResource(if (made.before != null) R.string.shrink_done_title else R.string.photos_to_pdf)) },
            text = {
                Text(
                    if (made.before != null) {
                        stringResource(R.string.shrink_done_body, fileSizeLabel(made.before).orEmpty(), fileSizeLabel(made.size).orEmpty())
                    } else {
                        pluralStringResource(R.plurals.photos_left_out, made.leftOut, made.leftOut)
                    },
                )
            },
            confirmButton = { TextButton(onClick = { save(made.file, made.name) }) { Text(stringResource(R.string.save_copy)) } },
            dismissButton = { TextButton(onClick = vm::handled) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * Photos to PDF: Android's own photo picker, which gives PageWright the photos picked and nothing else, then the paper.
 * Returns the function that starts it.
 */
@Composable
fun rememberPhotosToPdf(vm: MakeViewModel, onNoPicker: () -> Unit): () -> Unit {
    var picked by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var paper by rememberSaveable { mutableStateOf(Paper.A4) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
        picked = uris.map { it.toString() }
    }
    if (picked.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { picked = emptyList() },
            title = { Text(pluralStringResource(R.plurals.photos_picked, picked.size, picked.size)) },
            text = {
                Column(Modifier.selectableGroup()) {
                    Text(stringResource(R.string.photos_paper), modifier = Modifier.padding(bottom = 8.dp))
                    PickRow(stringResource(R.string.paper_a4), paper == Paper.A4) { paper = Paper.A4 }
                    PickRow(stringResource(R.string.paper_letter), paper == Paper.LETTER) { paper = Paper.LETTER }
                    PickRow(stringResource(R.string.paper_photo), paper == Paper.PHOTO) { paper = Paper.PHOTO }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val uris = picked.map(Uri::parse)
                    picked = emptyList()
                    vm.photos(uris, paper)
                }) { Text(stringResource(R.string.make_pdf)) }
            },
            dismissButton = { TextButton(onClick = { picked = emptyList() }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    return {
        try {
            pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            onNoPicker()
        }
    }
}

/** Which pages to save as pictures. [page] is the one being read, counted from 0. */
@Composable
fun PicturesDialog(page: Int, pageCount: Int, onPick: (pages: List<Int>?) -> Unit, onDismiss: () -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pages_as_pictures)) },
        text = {
            Column(Modifier.selectableGroup()) {
                Text(stringResource(R.string.pictures_body), modifier = Modifier.padding(bottom = 8.dp))
                PickRow(stringResource(R.string.pictures_this_page, page + 1), !all) { all = false }
                PickRow(pluralStringResource(R.plurals.pictures_all_pages, pageCount, pageCount), all) { all = true }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(if (all) null else listOf(page)) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** How small to make a copy. */
@Composable
fun ShrinkDialog(onPick: (ShrinkLevel) -> Unit, onDismiss: () -> Unit) {
    var level by rememberSaveable { mutableStateOf(ShrinkLevel.GOOD) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.make_smaller)) },
        text = {
            Column(Modifier.selectableGroup()) {
                Text(stringResource(R.string.shrink_body), modifier = Modifier.padding(bottom = 8.dp))
                PickRow(stringResource(R.string.shrink_good), level == ShrinkLevel.GOOD, stringResource(R.string.shrink_good_hint)) { level = ShrinkLevel.GOOD }
                PickRow(stringResource(R.string.shrink_smallest), level == ShrinkLevel.SMALLEST, stringResource(R.string.shrink_smallest_hint)) {
                    level = ShrinkLevel.SMALLEST
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(level) }) { Text(stringResource(R.string.make_copy)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PickRow(label: String, selected: Boolean, hint: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(10.dp))
        Column {
            Text(label)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
