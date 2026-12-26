package app.plainwright.page.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.page.PageWrightApp
import app.plainwright.page.R
import app.plainwright.page.fill.FieldKind
import app.plainwright.page.fill.FieldValue
import app.plainwright.page.fill.FillFailure
import app.plainwright.page.fill.FillProblem
import app.plainwright.page.fill.FillState
import app.plainwright.page.fill.FillViewModel
import app.plainwright.page.fill.FormField
import app.plainwright.page.fill.Ink
import app.plainwright.page.fill.Marks
import app.plainwright.page.fill.Placed
import app.plainwright.page.fill.MarkStyle
import app.plainwright.page.fill.MarkerColors
import app.plainwright.page.fill.PenColors
import app.plainwright.page.fill.PlacedDrawing
import app.plainwright.page.fill.PlacedHighlight
import app.plainwright.page.fill.PlacedNote
import app.plainwright.page.fill.PlacedSignature
import app.plainwright.page.fill.PlacedText
import app.plainwright.page.fill.PlacedTick
import app.plainwright.page.fill.Prepared
import app.plainwright.page.fill.SaveOutcome
import app.plainwright.page.fill.TextLayout
import app.plainwright.page.fill.Widget
import app.plainwright.page.fill.Written
import app.plainwright.page.fill.filledCopyName
import app.plainwright.page.fill.keepOnPage
import app.plainwright.page.fill.nearestTo
import app.plainwright.page.fill.saveFilledCopy
import kotlinx.coroutines.launch
import java.io.File

/** The tool waiting for a tap on a page. */
enum class FillTool { NONE, HIGHLIGHT, UNDERLINE, STRIKE, DRAW, NOTE, TEXT, TICK, SIGNATURE }

/** How a tool marks words, or null when it doesn't. */
private val FillTool.style: MarkStyle?
    get() = when (this) {
        FillTool.HIGHLIGHT -> MarkStyle.HIGHLIGHT
        FillTool.UNDERLINE -> MarkStyle.UNDERLINE
        FillTool.STRIKE -> MarkStyle.STRIKE
        else -> null
    }

/** The highlighter, the lines for words and the pen stay in hand for mark after mark, until Done. */
private val FillTool.stays: Boolean get() = style != null || this == FillTool.DRAW

/** What the text box at the bottom is typing into: a form field, or text placed on a page. */
private sealed interface Editing {
    data class Field(val id: Int) : Editing
    data class Item(val id: Long) : Editing
}

/** Where a signature drawn on the pad goes: wherever the next tap is, or straight into a signature field. */
private sealed interface PadTarget {
    data object Tap : PadTarget
    data class Field(val id: Int, val widget: Int) : PadTarget
}

/** The questions and messages Fill & sign can show. */
private sealed interface FillDialog {
    data object Leave : FillDialog
    data object SaveChoice : FillDialog
    data object CopyOnly : FillDialog
    data class Problems(val problems: List<FillProblem>) : FillDialog
    data object BuildFailed : FillDialog
    data object ChangedMeanwhile : FillDialog
    data object NotSaved : FillDialog
    data class NotRestored(val rescue: String) : FillDialog
}

/**
 * Fill & sign: the pages with their form fields, and a bar of tools at the bottom (Text, Tick, Signature). Tap a field
 * to fill it in; pick a tool and tap a page to put text, a tick or your signature there. Save writes everything into
 * the PDF, or into a copy of it.
 *
 * [onClose] goes back to reading the file. [onSavedInto] is called once the file itself holds the changes, and
 * [onSavedCopy] with a filled-in copy saved elsewhere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FillScreen(
    uri: Uri,
    vm: FillViewModel,
    onClose: () -> Unit,
    onSavedInto: (Uri, filledFields: Boolean) -> Unit,
    onSavedCopy: (Uri) -> Unit,
) {
    LaunchedEffect(uri) { vm.open(uri) }
    val state by vm.state.collectAsStateWithLifecycle()
    val app = LocalContext.current.applicationContext as PageWrightApp
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var tool by rememberSaveable { mutableStateOf(FillTool.NONE) }
    var markerColor by rememberSaveable { mutableIntStateOf(MarkerColors.all.first()) }
    var penColor by rememberSaveable { mutableIntStateOf(PenColors.all.first()) }
    // Lines under and through words are red to begin with, as a teacher's are, so they stand out from the text.
    var lineColor by rememberSaveable { mutableIntStateOf(PenColors.all[1]) }
    fun colorOf(which: FillTool) = when {
        which == FillTool.HIGHLIGHT -> markerColor
        which.style != null -> lineColor
        else -> penColor
    }
    var selected by remember { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<Editing?>(null) }
    var reveal by remember { mutableStateOf<Widget?>(null) }
    var choosing by remember { mutableStateOf<FormField?>(null) }
    var pad by remember { mutableStateOf<PadTarget?>(null) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<FillDialog?>(null) }
    // A finished PDF waiting for Android's Save screen. Kept across it, in case Android stops PageWright meanwhile.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingIsRescue by rememberSaveable { mutableStateOf(false) }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PDF)) { target ->
        val path = pending ?: return@rememberLauncherForActivityResult
        val rescue = pendingIsRescue
        pending = null
        pendingIsRescue = false
        if (target == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = saveFilledCopy(app, File(path), target)
            when {
                !saved -> snackbar.showSnackbar(res.getString(R.string.copy_failed))
                // The original, kept safe after a failed save: the changes are still here to save as well.
                rescue -> snackbar.showSnackbar(res.getString(R.string.copy_saved, state.name))
                else -> {
                    vm.close()
                    onSavedCopy(target)
                }
            }
        }
    }

    fun saveAs(path: String, name: String, rescue: Boolean) {
        pending = path
        pendingIsRescue = rescue
        try {
            create.launch(name)
        } catch (_: ActivityNotFoundException) {
            pending = null
            scope.launch { snackbar.showSnackbar(res.getString(R.string.copy_failed)) }
        }
    }

    fun finishEditing() {
        val item = (editing as? Editing.Item)?.let { e -> state.placed.firstOrNull { it.id == e.id } }
        if (item is Written && item.text.isBlank()) {
            vm.discard(item.id)
            selected = null
        }
        editing = null
        reveal = null
    }

    fun close() {
        vm.close()
        onClose()
    }

    fun requestClose() {
        finishEditing()
        if (state.changed) dialog = FillDialog.Leave else close()
    }

    fun signField(field: FormField, widget: Widget, ink: Ink) {
        val box = widget.box
        val width = minOf(box.width * 0.92f, box.height * 0.92f / ink.aspect)
        val x = box.left + (box.width - width) / 2
        val y = box.top + (box.height - width * ink.aspect) / 2
        selected = vm.place { PlacedSignature(it, widget.page, x, y, width, ink) }
    }

    fun useField(field: FormField, widget: Widget) {
        finishEditing()
        selected = null
        tool = FillTool.NONE
        when (field.kind) {
            is FieldKind.Text -> {
                editing = Editing.Field(field.id)
                reveal = widget
            }
            FieldKind.Toggle -> vm.setValue(field, FieldValue.Toggle((state.valueOf(field) as? FieldValue.Toggle)?.on != true))
            FieldKind.Radio -> vm.setValue(field, FieldValue.Radio(widget.index))
            is FieldKind.Choice -> choosing = field
            FieldKind.Signature -> {
                val ink = state.signature
                if (ink != null) signField(field, widget, ink) else pad = PadTarget.Field(field.id, widget.index)
            }
        }
    }

    fun place(page: Int, x: Float, y: Float) {
        val geometry = state.pages.getOrNull(page) ?: return
        when (tool) {
            FillTool.TEXT -> {
                val size = TextLayout.DEFAULT_SIZE
                // The tap marks where the first line sits, a little left of the first letter.
                val (px, py) = keepOnPage(x, y - size * TextLayout.LINE_HEIGHT / 2, size * 4, size * TextLayout.LINE_HEIGHT, geometry)
                val id = vm.place { PlacedText(it, page, px, py, "", size) }
                selected = id
                editing = Editing.Item(id)
            }
            FillTool.TICK -> {
                val size = Marks.TICK_SIZE
                val (px, py) = keepOnPage(x - size / 2, y - size / 2, size, size, geometry)
                selected = vm.place { PlacedTick(it, page, px, py, size) }
            }
            FillTool.SIGNATURE -> {
                val ink = state.signature ?: return
                val width = minOf(140f, geometry.width * 0.45f)
                val height = width * ink.aspect
                val (px, py) = keepOnPage(x - width / 2, y - height / 2, width, height, geometry)
                selected = vm.place { PlacedSignature(it, page, px, py, width, ink) }
            }
            FillTool.NOTE -> {
                val empty = PlacedNote(0, page, x, y, "")
                val (px, py) = keepOnPage(x, y, empty.box.width, empty.box.height, geometry)
                val id = vm.place { empty.copy(id = it, x = px, y = py) }
                selected = id
                editing = Editing.Item(id)
            }
            // These mark by drawing over the page, not by a tap on it.
            FillTool.HIGHLIGHT, FillTool.UNDERLINE, FillTool.STRIKE, FillTool.DRAW, FillTool.NONE -> return
        }
        tool = FillTool.NONE
    }

    fun onPageTap(page: Int, x: Float, y: Float, slop: Float) {
        if (tool != FillTool.NONE) {
            finishEditing()
            place(page, x, y)
            return
        }
        // Things placed on the page sit above the form's fields; the last placed is on top.
        val item = state.placed.filter { it.page == page && it.distanceTo(x, y) <= slop }.asReversed().minByOrNull { it.distanceTo(x, y) }
        if (item != null) {
            val wasSelected = selected == item.id
            finishEditing()
            selected = item.id
            if (wasSelected && item is Written) editing = Editing.Item(item.id)
            return
        }
        val hit = nearestTo(state.widgetsByPage[page].orEmpty(), x, y, slop) { it.second.box }
        if (hit != null) {
            useField(hit.first, hit.second)
            return
        }
        finishEditing()
        selected = null
    }

    fun prepareThen(flatten: Boolean = false, next: (File) -> Unit) {
        scope.launch {
            when (val prepared = vm.prepare(flatten)) {
                is Prepared.Ready -> next(prepared.file)
                is Prepared.Problems -> dialog = FillDialog.Problems(prepared.problems)
                Prepared.Failed -> dialog = FillDialog.BuildFailed
            }
        }
    }

    // A copy is usually sent on or kept as the finished form: its answers become part of the page, so every PDF app
    // (and PageWright itself on Android 14 and older) shows them.
    fun saveCopy() = prepareThen(flatten = true) { file -> saveAs(file.path, filledCopyName(state.name, state.signedOnly, state.markedOnly), rescue = false) }

    fun saveInto() = prepareThen { file ->
        scope.launch {
            when (val outcome = vm.replaceOriginal(file)) {
                SaveOutcome.Saved -> {
                    vm.close()
                    onSavedInto(uri, state.values.isNotEmpty())
                }
                SaveOutcome.ChangedMeanwhile -> dialog = FillDialog.ChangedMeanwhile
                SaveOutcome.NotSaved -> dialog = FillDialog.NotSaved
                is SaveOutcome.NotRestored -> dialog = FillDialog.NotRestored(outcome.rescue.path)
            }
        }
    }

    fun requestSave() {
        finishEditing()
        selected = null
        tool = FillTool.NONE
        dialog = if (state.canWrite) FillDialog.SaveChoice else FillDialog.CopyOnly
    }

    BackHandler {
        when {
            state.busy -> Unit
            editing != null -> finishEditing()
            tool != FillTool.NONE -> tool = FillTool.NONE
            selected != null -> selected = null
            else -> requestClose()
        }
    }

    val insets = safeInsets
    Scaffold(
        contentWindowInsets = insets,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    windowInsets = insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    navigationIcon = {
                        IconButton(onClick = ::requestClose, enabled = !state.busy) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close))
                        }
                    },
                    title = {
                        Column {
                            Text(
                                stringResource(R.string.fill_sign),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (state.name.isNotEmpty()) {
                                Text(
                                    state.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    actions = {
                        if (!state.loading && state.failure == null) {
                            IconButton(
                                onClick = {
                                    finishEditing()
                                    selected = null
                                    vm.undo()
                                },
                                enabled = state.canUndo && !state.busy,
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = stringResource(R.string.undo_last))
                            }
                            TextButton(onClick = ::requestSave, enabled = state.changed && !state.busy) {
                                Text(stringResource(R.string.save))
                            }
                        }
                    },
                )
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        bottomBar = {
            if (!state.loading && state.failure == null) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(
                        Modifier.windowInsetsPadding(
                            WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                        ),
                    ) {
                        val item = state.placed.firstOrNull { it.id == selected }
                        val edit = editing
                        when {
                            edit != null -> EditBar(
                                state = state,
                                editing = edit,
                                onText = { text ->
                                    when (edit) {
                                        is Editing.Field -> state.fields.firstOrNull { it.id == edit.id }?.let { vm.setValue(it, FieldValue.Text(text)) }
                                        is Editing.Item -> vm.update(edit.id) { (it as? Written)?.withText(text) ?: it }
                                    }
                                },
                                onGo = { field ->
                                    editing = Editing.Field(field.id)
                                    reveal = field.widgets.first()
                                },
                                onDone = ::finishEditing,
                            )
                            item != null -> ItemBar(
                                item = item,
                                onEdit = { editing = Editing.Item(item.id) },
                                onSize = { up -> vm.update(item.id) { resized(it, up, state) } },
                                onDelete = {
                                    vm.remove(item.id)
                                    selected = null
                                },
                                onDone = { selected = null },
                            )
                            else -> ToolBar(
                                tool = tool,
                                color = colorOf(tool),
                                onColor = {
                                    when {
                                        tool == FillTool.HIGHLIGHT -> markerColor = it
                                        tool.style != null -> lineColor = it
                                        else -> penColor = it
                                    }
                                },
                                onTool = { picked ->
                                    tool = when {
                                        picked == tool -> FillTool.NONE
                                        picked == FillTool.SIGNATURE -> {
                                            if (state.signature == null) pad = PadTarget.Tap else sheet = true
                                            FillTool.NONE
                                        }
                                        else -> picked
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.failure != null -> FillFailurePanel(state.failure!!, onBack = ::close)
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val ask = state.ask
                    if (ask != null) PasswordDialog(state.name, ask, onUnlock = vm::unlock, onCancel = ::close) else CircularProgressIndicator()
                }
                else -> FillPages(
                    state = state,
                    listState = listState,
                    pageImage = vm::pageImage,
                    selected = selected,
                    editingField = (editing as? Editing.Field)?.id,
                    reveal = reveal,
                    notice = when {
                        state.fieldsUnsupported -> stringResource(R.string.fields_unsupported)
                        state.fields.isEmpty() -> stringResource(R.string.no_fields)
                        else -> null
                    },
                    onPageTap = ::onPageTap,
                    onField = ::useField,
                    onMove = { id, dx, dy ->
                        vm.update(id) { item ->
                            val geometry = state.pages[item.page]
                            val (x, y) = keepOnPage(item.x + dx, item.y + dy, item.box.width, item.box.height, geometry)
                            item.movedTo(x, y)
                        }
                    },
                    onResize = { id, dx ->
                        vm.update(id) { item ->
                            if (item !is PlacedSignature) return@update item
                            val geometry = state.pages[item.page]
                            item.copy(width = (item.width + dx).coerceIn(MIN_SIGNATURE, geometry.width - item.x))
                        }
                    },
                    marking = if (!tool.stays) null else Marking(
                        style = tool.style,
                        rgb = colorOf(tool),
                        words = vm::words,
                        onHighlight = { page, boxes ->
                            tool.style?.let { style -> vm.place { PlacedHighlight(it, page, boxes, colorOf(tool), style) } }
                        },
                        onLine = { page, points -> vm.place { PlacedDrawing.of(it, page, points, penColor) } },
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp),
                )
            }
        }
    }

    choosing?.let { field ->
        ChoiceDialog(
            field = field,
            value = state.valueOf(field) as? FieldValue.Choice ?: FieldValue.Choice(emptyList()),
            onPick = { vm.setValue(field, it) },
            onDismiss = { choosing = null },
        )
    }

    pad?.let { target ->
        SignaturePadDialog(
            onSave = { ink ->
                vm.saveSignature(ink)
                pad = null
                when (target) {
                    PadTarget.Tap -> tool = FillTool.SIGNATURE
                    is PadTarget.Field -> {
                        val field = state.fields.firstOrNull { it.id == target.id }
                        val widget = field?.widgets?.firstOrNull { it.index == target.widget }
                        if (field != null && widget != null) signField(field, widget, ink)
                    }
                }
            },
            onDismiss = { pad = null },
        )
    }

    val signature = state.signature
    if (sheet && signature != null) {
        SignatureSheet(
            ink = signature,
            onAdd = {
                sheet = false
                tool = FillTool.SIGNATURE
            },
            onRedraw = {
                sheet = false
                pad = PadTarget.Tap
            },
            onDelete = {
                sheet = false
                vm.deleteSignature()
                scope.launch { snackbar.showSnackbar(res.getString(R.string.signature_deleted)) }
            },
            onDismiss = { sheet = false },
        )
    }

    dialog?.let { shown ->
        FillDialogs(
            dialog = shown,
            name = state.name,
            signed = state.digitallySigned,
            locked = state.locked,
            onDismiss = { dialog = null },
            onLeave = {
                dialog = null
                close()
            },
            onSaveInto = {
                dialog = null
                saveInto()
            },
            onSaveCopy = {
                dialog = null
                saveCopy()
            },
            onSaveRescue = { path ->
                dialog = null
                saveAs(path, state.name.ifBlank { "Original.pdf" }, rescue = true)
            },
        )
    }
}

private const val PDF = "application/pdf"

/** The smallest a signature may be made, in points. */
private const val MIN_SIGNATURE = 30f

/** [item] one step bigger or smaller, kept on its page. */
private fun resized(item: Placed, up: Boolean, state: FillState): Placed {
    val geometry = state.pages[item.page]
    return when (item) {
        is PlacedText -> item.copy(size = TextLayout.step(item.size, up))
        is PlacedTick -> item.copy(size = TextLayout.step(item.size, up).coerceAtLeast(8f))
        is PlacedSignature -> item.copy(width = (item.width * if (up) 1.15f else 1 / 1.15f).coerceIn(MIN_SIGNATURE, geometry.width - item.x))
        is PlacedHighlight, is PlacedDrawing, is PlacedNote -> item
    }
}

@Composable
private fun ToolBar(tool: FillTool, color: Int, onColor: (Int) -> Unit, onTool: (FillTool) -> Unit) {
    if (tool != FillTool.NONE) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(
                    when (tool) {
                        FillTool.HIGHLIGHT, FillTool.UNDERLINE, FillTool.STRIKE -> R.string.hint_highlight
                        FillTool.DRAW -> R.string.hint_draw
                        FillTool.NOTE -> R.string.hint_note
                        FillTool.TEXT -> R.string.hint_text
                        FillTool.TICK -> R.string.hint_tick
                        else -> R.string.hint_signature
                    },
                ),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { onTool(FillTool.NONE) }) {
                Text(stringResource(if (tool.stays) R.string.done else R.string.cancel))
            }
        }
    }
    if (tool.stays) {
        val names = if (tool == FillTool.HIGHLIGHT) {
            listOf(R.string.color_yellow, R.string.color_green, R.string.color_pink, R.string.color_blue)
        } else {
            listOf(R.string.color_black, R.string.color_red, R.string.color_blue, R.string.color_green)
        }
        Row(Modifier.padding(horizontal = 8.dp).selectableGroup()) {
            (if (tool == FillTool.HIGHLIGHT) MarkerColors.all else PenColors.all).forEachIndexed { i, rgb ->
                val name = stringResource(names[i])
                Box(
                    Modifier
                        .size(48.dp)
                        .selectable(selected = rgb == color, role = Role.RadioButton) { onColor(rgb) }
                        .semantics { contentDescription = name },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(if (rgb == color) 34.dp else 26.dp)
                            .background(solid(rgb), CircleShape)
                            .border(
                                if (rgb == color) 3.dp else 1.dp,
                                if (rgb == color) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                CircleShape,
                            ),
                    )
                }
            }
        }
    }
    val tools = listOf(
        Triple(FillTool.HIGHLIGHT, Icons.Outlined.BorderColor, R.string.tool_highlight),
        Triple(FillTool.UNDERLINE, Icons.Outlined.FormatUnderlined, R.string.tool_underline),
        Triple(FillTool.STRIKE, Icons.Outlined.FormatStrikethrough, R.string.tool_strike),
        Triple(FillTool.DRAW, Icons.Outlined.Draw, R.string.tool_draw),
        Triple(FillTool.NOTE, Icons.Outlined.StickyNote2, R.string.tool_note),
        Triple(FillTool.TEXT, Icons.Outlined.TextFields, R.string.tool_text),
        Triple(FillTool.TICK, Icons.Outlined.Check, R.string.tool_tick),
        Triple(FillTool.SIGNATURE, Icons.Outlined.Gesture, R.string.tool_signature),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Side by side when they fit; on a narrow phone, or with large text, the row scrolls sideways.
        val each = maxOf(maxWidth / tools.size, 62.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
            tools.forEach { (which, icon, label) ->
                BarButton(icon, stringResource(label), selected = tool == which, modifier = Modifier.width(each), tight = true) { onTool(which) }
            }
        }
    }
}

@Composable
private fun ItemBar(item: Placed, onEdit: () -> Unit, onSize: (up: Boolean) -> Unit, onDelete: () -> Unit, onDone: () -> Unit) {
    Text(
        stringResource(
            when (item) {
                is PlacedSignature -> R.string.hint_move_resize
                is PlacedHighlight -> if (item.style == MarkStyle.HIGHLIGHT) R.string.hint_highlighted else R.string.hint_lined
                else -> R.string.hint_move
            },
        ),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        if (item is Written) BarButton(Icons.Outlined.Edit, stringResource(R.string.edit_text), onClick = onEdit)
        if (item is PlacedText || item is PlacedTick || item is PlacedSignature) {
            BarButton(Icons.Outlined.Remove, stringResource(R.string.smaller)) { onSize(false) }
            BarButton(Icons.Outlined.Add, stringResource(R.string.bigger)) { onSize(true) }
        }
        BarButton(Icons.Outlined.Delete, stringResource(R.string.delete), onClick = onDelete)
        BarButton(Icons.Outlined.Check, stringResource(R.string.done), onClick = onDone)
    }
}

/** An icon over a word, as in the bottom bars of most PDF apps. */
@Composable
private fun BarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    /** Less room at the sides, where many sit in a row. */
    tight: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = if (tight) 1.dp else 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).size(24.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

/**
 * The text box above the keyboard. For a form field it shows the field's name, and arrows to go to the previous or next
 * field; for text on a page, which page it is on.
 */
@Composable
private fun EditBar(
    state: FillState,
    editing: Editing,
    onText: (String) -> Unit,
    onGo: (FormField) -> Unit,
    onDone: () -> Unit,
) {
    val field = (editing as? Editing.Field)?.let { e -> state.fields.firstOrNull { it.id == e.id } }
    val item = (editing as? Editing.Item)?.let { e -> state.placed.firstOrNull { it.id == e.id } as? Written }
    val kind = field?.kind as? FieldKind.Text
    val current = when {
        field != null -> (state.valueOf(field) as? FieldValue.Text)?.text.orEmpty()
        else -> item?.text.orEmpty()
    }
    val order = state.textFieldsInOrder
    val at = field?.let { f -> order.indexOfFirst { it.id == f.id } } ?: -1
    val previous = order.getOrNull(at - 1).takeIf { at > 0 }
    val next = order.getOrNull(at + 1).takeIf { at >= 0 }
    val multiline = kind?.multiline ?: true
    val maxLength = kind?.maxLength

    var text by remember(editing) { mutableStateOf(TextFieldValue(current, TextRange(current.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(editing) { focus.requestFocus() }

    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            field?.label ?: stringResource(R.string.placed_text, (item?.page ?: 0) + 1),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (field != null) {
            IconButton(onClick = { previous?.let(onGo) }, enabled = previous != null) {
                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = stringResource(R.string.previous_field))
            }
            IconButton(onClick = { next?.let(onGo) }, enabled = next != null) {
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = stringResource(R.string.next_field))
            }
        }
        TextButton(onClick = onDone) { Text(stringResource(R.string.done)) }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { new ->
            val limited = if (maxLength != null && new.text.length > maxLength) new.copy(text = new.text.take(maxLength)) else new
            text = limited
            if (limited.text != current) onText(limited.text)
        },
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp).focusRequester(focus),
        singleLine = !multiline,
        maxLines = if (multiline) 4 else 1,
        supportingText = if (maxLength != null) {
            { Text("${text.text.length} / $maxLength") }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = when {
                multiline -> ImeAction.Default
                next != null -> ImeAction.Next
                else -> ImeAction.Done
            },
        ),
        keyboardActions = KeyboardActions(onNext = { next?.let(onGo) }, onDone = { onDone() }),
    )
}

/** Picks a value for a list or drop-down field. Editable drop-downs also take text of your own. */
@Composable
private fun ChoiceDialog(field: FormField, value: FieldValue.Choice, onPick: (FieldValue.Choice) -> Unit, onDismiss: () -> Unit) {
    val kind = field.kind as? FieldKind.Choice ?: return
    var picked by remember(field.id) { mutableStateOf(value.picked) }
    var own by remember(field.id) {
        mutableStateOf(value.picked.firstOrNull()?.takeIf { v -> kind.editable && kind.options.none { it.value == v } }.orEmpty())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(field.label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(kind.options) { option ->
                        val on = option.value in picked
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(value = on, role = if (kind.multiple) Role.Checkbox else Role.RadioButton) {
                                    if (kind.multiple) {
                                        picked = if (on) picked - option.value else picked + option.value
                                    } else {
                                        onPick(FieldValue.Choice(listOf(option.value)))
                                        onDismiss()
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (kind.multiple) Checkbox(checked = on, onCheckedChange = null) else RadioButton(selected = on, onClick = null)
                            Text(option.label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                if (kind.editable) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    OutlinedTextField(
                        value = own,
                        onValueChange = { own = it },
                        label = { Text(stringResource(R.string.type_your_own)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (own.isNotBlank()) onPick(FieldValue.Choice(listOf(own.trim())))
                            onDismiss()
                        }),
                    )
                }
            }
        },
        confirmButton = {
            when {
                kind.multiple -> TextButton(onClick = {
                    onPick(FieldValue.Choice(kind.options.map { it.value }.filter { it in picked }))
                    onDismiss()
                }) { Text(stringResource(R.string.done)) }
                kind.editable -> TextButton(onClick = {
                    if (own.isNotBlank()) onPick(FieldValue.Choice(listOf(own.trim())))
                    onDismiss()
                }) { Text(stringResource(R.string.done)) }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onPick(FieldValue.Choice(emptyList()))
                onDismiss()
            }) { Text(stringResource(R.string.clear)) }
        },
    )
}

@Composable
private fun FillDialogs(
    dialog: FillDialog,
    name: String,
    signed: Boolean,
    locked: Boolean,
    onDismiss: () -> Unit,
    onLeave: () -> Unit,
    onSaveInto: () -> Unit,
    onSaveCopy: () -> Unit,
    onSaveRescue: (String) -> Unit,
) {
    val signedNote = if (signed) "\n\n" + stringResource(R.string.signed_warning) else ""
    when (dialog) {
        FillDialog.Leave -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.leave_title)) },
            text = { Text(stringResource(R.string.leave_body)) },
            confirmButton = { TextButton(onClick = onLeave) { Text(stringResource(R.string.leave)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.keep_editing)) } },
        )
        FillDialog.SaveChoice -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.save_title)) },
            text = { Text(stringResource(R.string.save_body, name) + signedNote) },
            confirmButton = {
                Row {
                    TextButton(onClick = onSaveCopy) { Text(stringResource(R.string.save_copy)) }
                    TextButton(onClick = onSaveInto) { Text(stringResource(R.string.save)) }
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
        FillDialog.CopyOnly -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.save_copy_title)) },
            text = { Text(stringResource(if (locked) R.string.save_locked_copy_body else R.string.save_copy_body, name) + signedNote) },
            confirmButton = { TextButton(onClick = onSaveCopy) { Text(stringResource(R.string.save_copy)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
        is FillDialog.Problems -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.cant_save_title)) },
            text = {
                val lines = dialog.problems.distinct().map { problem ->
                    when (problem) {
                        is FillProblem.FieldLetters -> stringResource(R.string.problem_field_letters, problem.label)
                        is FillProblem.FieldBroken -> stringResource(R.string.problem_field_broken, problem.label)
                        is FillProblem.TextLetters -> stringResource(R.string.problem_text_letters, problem.page + 1)
                    }
                }
                Text((lines + stringResource(R.string.problems_after)).joinToString("\n\n"))
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
        )
        FillDialog.BuildFailed -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.not_saved_title)) },
            text = { Text(stringResource(R.string.build_failed)) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
        )
        FillDialog.ChangedMeanwhile -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.changed_meanwhile_title)) },
            text = { Text(stringResource(R.string.changed_meanwhile_body, name)) },
            confirmButton = { TextButton(onClick = onSaveCopy) { Text(stringResource(R.string.save_copy)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
        FillDialog.NotSaved -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.not_saved_title)) },
            text = { Text(stringResource(R.string.not_saved_body, name)) },
            confirmButton = { TextButton(onClick = onSaveCopy) { Text(stringResource(R.string.save_copy)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
        is FillDialog.NotRestored -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.not_saved_title)) },
            text = { Text(stringResource(R.string.not_restored_body, name)) },
            confirmButton = { TextButton(onClick = { onSaveRescue(dialog.rescue) }) { Text(stringResource(R.string.save_original)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.not_now)) } },
        )
    }
}

@Composable
private fun FillFailurePanel(failure: FillFailure, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.fill_sign),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(
                when (failure) {
                    FillFailure.LOCKED -> R.string.fill_locked
                    FillFailure.UNREACHABLE -> R.string.fill_unreachable
                    FillFailure.UNREADABLE -> R.string.fill_unreadable
                },
            ),
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onBack, modifier = Modifier.padding(top = 24.dp)) { Text(stringResource(R.string.back_to_file)) }
    }
}
