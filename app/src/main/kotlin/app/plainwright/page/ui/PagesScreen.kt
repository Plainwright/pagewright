package app.plainwright.page.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Output
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.page.PageWrightApp
import app.plainwright.page.R
import app.plainwright.page.fill.saveFilledCopy
import app.plainwright.page.pages.CopyKind
import app.plainwright.page.pages.PageList
import app.plainwright.page.pages.PageRef
import app.plainwright.page.pages.PagesFailure
import app.plainwright.page.pages.PagesMessage
import app.plainwright.page.pages.PagesState
import app.plainwright.page.pages.PagesViewModel
import app.plainwright.page.pages.pagesCopyName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.min

/** The questions and messages Organise pages can show. */
private enum class PagesDialog { LEAVE, CANT_DELETE_ALL, BUILD_FAILED }

/**
 * Organise pages: every page as a small picture in a grid. Tap pages to pick them, then Rotate, Delete or Extract them
 * (extracting saves the picked pages as a new PDF). Touch and hold a page to drag it somewhere else. Merge adds the
 * pages of another PDF at the end. Save makes a new PDF with Android's Save screen: the file that was opened is never
 * changed.
 *
 * [startWithMerge] opens the file picker for a PDF to merge as soon as the pages are ready. [onClose] goes back to
 * reading the file, [onSaved] gets the new PDF saved with Save, and [onExtracted] each PDF saved with Extract.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagesScreen(
    uri: Uri,
    vm: PagesViewModel,
    startWithMerge: Boolean,
    onClose: () -> Unit,
    onSaved: (Uri) -> Unit,
    onExtracted: (Uri) -> Unit,
) {
    LaunchedEffect(uri) { vm.open(uri) }
    val state by vm.state.collectAsStateWithLifecycle()
    val app = LocalContext.current.applicationContext as PageWrightApp
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val gridState = rememberLazyGridState()
    var dialog by remember { mutableStateOf<PagesDialog?>(null) }

    // A new PDF waiting for Android's Save screen, and whether it holds extracted pages. Kept across the Save screen.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingName by rememberSaveable { mutableStateOf("") }
    var pendingExtract by rememberSaveable { mutableStateOf(false) }
    var mergeAsked by rememberSaveable { mutableStateOf(false) }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PDF)) { target ->
        val path = pending ?: return@rememberLauncherForActivityResult
        val extract = pendingExtract
        val name = pendingName
        pending = null
        if (target == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = saveFilledCopy(app, File(path), target)
            when {
                !saved -> snackbar.showSnackbar(res.getString(R.string.copy_failed))
                extract -> {
                    vm.clearSelection()
                    onExtracted(target)
                    val savedName = withContext(Dispatchers.IO) { app.files.details(target).name }.ifBlank { name }
                    snackbar.showSnackbar(res.getString(R.string.extracted_saved, savedName))
                }
                else -> {
                    vm.close()
                    onSaved(target)
                }
            }
        }
    }

    val merge = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) vm.merge(picked)
    }

    fun pickMerge() {
        try {
            merge.launch(arrayOf(PDF))
        } catch (_: ActivityNotFoundException) {
            scope.launch { snackbar.showSnackbar(res.getString(R.string.no_file_picker)) }
        }
    }

    fun saveAs(pages: List<PageRef>, name: String, extract: Boolean) {
        scope.launch {
            val file = vm.prepare(pages)
            if (file == null) {
                dialog = PagesDialog.BUILD_FAILED
                return@launch
            }
            pending = file.path
            pendingName = name
            pendingExtract = extract
            try {
                create.launch(name)
            } catch (_: ActivityNotFoundException) {
                pending = null
                snackbar.showSnackbar(res.getString(R.string.copy_failed))
            }
        }
    }

    fun save() = saveAs(state.pages, pagesCopyName(state.name, if (state.merged) CopyKind.MERGED else CopyKind.EDITED), extract = false)

    fun extract() {
        val picked = PageList.extract(state.pages, state.selected)
        if (picked.isEmpty()) return
        saveAs(picked, pagesCopyName(state.name, CopyKind.EXTRACTED, state.pages, state.selected), extract = true)
    }

    fun close() {
        vm.close()
        onClose()
    }

    fun requestClose() {
        if (state.changed) dialog = PagesDialog.LEAVE else close()
    }

    LaunchedEffect(state.loading, state.failure) {
        if (startWithMerge && !mergeAsked && !state.loading && state.failure == null && state.uri != null) {
            mergeAsked = true
            pickMerge()
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        vm.messageShown()
        when (message) {
            is PagesMessage.Merged -> {
                // Show the pages just added.
                gridState.animateScrollToItem((state.pages.size - message.pages).coerceAtLeast(0))
                snackbar.showSnackbar(res.getQuantityString(R.plurals.merged_pages, message.pages, message.pages, message.name))
            }
            is PagesMessage.CantMerge -> snackbar.showSnackbar(
                res.getString(
                    when (message.failure) {
                        PagesFailure.LOCKED -> R.string.merge_locked
                        PagesFailure.UNREACHABLE -> R.string.merge_unreachable
                        PagesFailure.UNREADABLE -> R.string.merge_unreadable
                    },
                    message.name,
                ),
            )
        }
    }

    BackHandler {
        when {
            state.busy -> Unit
            state.selected.isNotEmpty() -> vm.clearSelection()
            else -> requestClose()
        }
    }

    val insets = safeInsets
    val ready = !state.loading && state.failure == null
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
                                stringResource(R.string.organise_pages),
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
                        if (ready) {
                            IconButton(onClick = vm::undo, enabled = state.canUndo && !state.busy) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = stringResource(R.string.undo))
                            }
                            TextButton(onClick = ::save, enabled = state.changed && !state.busy) {
                                Text(stringResource(R.string.save))
                            }
                        }
                    },
                )
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        bottomBar = {
            if (ready) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(
                        Modifier.windowInsetsPadding(
                            WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                        ),
                    ) {
                        PagesBar(
                            state = state,
                            onSelectAll = vm::selectAll,
                            onClear = vm::clearSelection,
                            onMerge = ::pickMerge,
                            onRotate = vm::rotateSelected,
                            onDelete = { if (!vm.deleteSelected()) dialog = PagesDialog.CANT_DELETE_ALL },
                            onExtract = ::extract,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.failure != null -> PagesFailurePanel(state.failure!!, onBack = ::close)
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (state.ask == null) CircularProgressIndicator()
                }
                else -> PageGrid(state = state, gridState = gridState, vm = vm, enabled = !state.busy)
            }
        }
    }

    state.ask?.let { waiting ->
        PasswordDialog(
            name = waiting.name,
            ask = waiting.ask,
            onUnlock = vm::unlock,
            onCancel = { if (waiting.merging) vm.cancelUnlock() else close() },
        )
    }

    when (dialog) {
        PagesDialog.LEAVE -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.leave_title)) },
            text = { Text(stringResource(R.string.leave_pages_body)) },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    close()
                }) { Text(stringResource(R.string.leave)) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.keep_editing)) } },
        )
        PagesDialog.CANT_DELETE_ALL -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.cant_delete_all_title)) },
            text = { Text(stringResource(R.string.cant_delete_all_body)) },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.ok)) } },
        )
        PagesDialog.BUILD_FAILED -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.not_saved_title)) },
            text = { Text(stringResource(R.string.pages_build_failed)) },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.ok)) } },
        )
        null -> Unit
    }
}

private const val PDF = "application/pdf"

/** The grid of pages. Tap to pick; touch and hold, then drag, to move. */
@Composable
private fun PageGrid(state: PagesState, gridState: LazyGridState, vm: PagesViewModel, enabled: Boolean) {
    val haptics = LocalHapticFeedback.current
    val currentState by rememberUpdatedState(state)
    val canDrag by rememberUpdatedState(enabled)
    val drag = rememberGridDrag(gridState) { from, to -> vm.dragMove(from, to) }
    val notice = listOfNotNull(
        state.lockedSource?.let { stringResource(R.string.pages_locked_copy, state.sources[it].name) },
        if (state.signed) stringResource(R.string.pages_signed) else null,
    ).joinToString("\n").ifEmpty { null }

    Column(Modifier.fillMaxSize()) {
        if (notice != null) {
            Text(
                notice,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 108.dp),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
                .pointerInput(drag) {
                    fun end() {
                        if (drag.draggingKey != null) vm.dragEnded()
                        drag.stop()
                    }
                    detectDragGesturesAfterLongPress(
                        onDragStart = { at ->
                            if (canDrag && drag.start(at)) {
                                vm.dragStarted()
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDrag = { change, amount ->
                            if (drag.draggingKey != null) {
                                change.consume()
                                drag.drag(amount)
                            }
                        },
                        onDragEnd = ::end,
                        onDragCancel = ::end,
                    )
                },
            contentPadding = PaddingValues(0.dp),
        ) {
            itemsIndexed(state.pages, key = { _, page -> page.id }) { position, page ->
                val dragging = drag.draggingKey == page.id
                val itemModifier = if (dragging) {
                    Modifier
                        .zIndex(1f)
                        .graphicsLayer {
                            translationX = drag.offset.x
                            translationY = drag.offset.y
                            scaleX = 1.06f
                            scaleY = 1.06f
                        }
                } else {
                    Modifier.animateItem()
                }
                PageCell(
                    state = state,
                    page = page,
                    position = position,
                    selected = page.id in state.selected,
                    dragging = dragging,
                    enabled = enabled,
                    vm = vm,
                    onMoveBy = { by ->
                        val from = currentState.pages.indexOfFirst { it.id == page.id }
                        vm.move(from, (from + by).coerceIn(0, currentState.pages.lastIndex))
                    },
                    modifier = itemModifier,
                )
            }
        }
    }
}

@Composable
private fun PageCell(
    state: PagesState,
    page: PageRef,
    position: Int,
    selected: Boolean,
    dragging: Boolean,
    enabled: Boolean,
    vm: PagesViewModel,
    onMoveBy: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val number = position + 1
    val source = state.sources.getOrNull(page.source)
    val fromOther = page.source != 0 && source != null
    val description = if (fromOther) {
        stringResource(R.string.page_from, number, source.name)
    } else {
        stringResource(R.string.page_n, number)
    }
    val stateText = stringResource(if (selected) R.string.picked else R.string.not_picked)
    val earlier = stringResource(R.string.move_earlier)
    val later = stringResource(R.string.move_later)
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier
            .padding(6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.12f) else Color.Transparent)
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox) { vm.toggle(page.id) }
            .semantics {
                contentDescription = description
                stateDescription = stateText
                customActions = buildList {
                    if (position > 0) add(CustomAccessibilityAction(earlier) { onMoveBy(-1); true })
                    if (position < state.pages.lastIndex) add(CustomAccessibilityAction(later) { onMoveBy(1); true })
                }
            }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            PageThumbnail(state = state, page = page, selected = selected, lifted = dragging, vm = vm)
            if (selected) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.padding(4.dp).size(24.dp).background(Color.White, CircleShape),
                )
            }
        }
        Text(
            number.toString(),
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        )
        if (fromOther) {
            Text(
                source.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * A page's picture, fitted into a box of the same shape for every page so the grid lines up, and turned the way it
 * will be saved. The turn animates the short way round.
 */
@Composable
private fun PageThumbnail(state: PagesState, page: PageRef, selected: Boolean, lifted: Boolean, vm: PagesViewModel) {
    val geometry = state.geometry(page)
    // Count whole turns, so going from 270 to 0 animates forward a quarter, not back three.
    var lastTurn by remember(page.id) { mutableIntStateOf(page.turn) }
    var target by remember(page.id) { mutableFloatStateOf(page.turn.toFloat()) }
    if (page.turn != lastTurn) {
        val step = ((page.turn - lastTurn) % 360 + 540) % 360 - 180
        target += if (step == -180) 180f else step.toFloat()
        lastTurn = page.turn
    }
    val angle by animateFloatAsState(target, label = "turn")

    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(THUMB_ASPECT), contentAlignment = Alignment.Center) {
        if (geometry == null || geometry.width <= 0f || geometry.height <= 0f) return@BoxWithConstraints
        val turned = page.turn % 180 != 0
        val shownWidth = if (turned) geometry.height else geometry.width
        val shownHeight = if (turned) geometry.width else geometry.height
        val scale = min(maxWidth.value / shownWidth, maxHeight.value / shownHeight)
        val pageWidth = (geometry.width * scale).dp
        val pageHeight = (geometry.height * scale).dp
        val px = with(LocalDensity.current) { pageWidth.roundToPx() }.coerceAtLeast(1)
        var bitmap by remember(page.source, page.index, px) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(page.source, page.index, px) {
            bitmap = vm.pageImage(page, px)?.asImageBitmap()
        }
        val border = when {
            selected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        }
        Box(
            Modifier
                .requiredSize(pageWidth, pageHeight)
                .rotate(angle)
                .shadow(if (lifted) 8.dp else 1.dp, RoundedCornerShape(2.dp))
                .background(Color.White)
                .border(border, RoundedCornerShape(2.dp)),
        ) {
            bitmap?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
        }
    }
}

/** Width over height of the box each page picture is fitted into: a portrait page, with room to turn. */
private const val THUMB_ASPECT = 0.78f

/** The bar at the bottom: Merge and Select all, or what to do with the pages picked. */
@Composable
private fun PagesBar(
    state: PagesState,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    onMerge: () -> Unit,
    onRotate: () -> Unit,
    onDelete: () -> Unit,
    onExtract: () -> Unit,
) {
    val picked = state.selected.size
    val enabled = !state.busy
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (picked == 0) stringResource(R.string.pages_hint) else pluralStringResource(R.plurals.pages_picked, picked, picked),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = if (picked == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        if (picked > 0) TextButton(onClick = onClear, enabled = enabled) { Text(stringResource(R.string.clear)) }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        if (picked == 0) {
            PagesButton(Icons.Outlined.FileOpen, stringResource(R.string.tool_merge), enabled, onMerge)
            PagesButton(Icons.Outlined.SelectAll, stringResource(R.string.select_all), enabled, onSelectAll)
        } else {
            PagesButton(Icons.Outlined.Rotate90DegreesCw, stringResource(R.string.tool_rotate), enabled, onRotate)
            PagesButton(Icons.Outlined.Delete, stringResource(R.string.delete), enabled, onDelete)
            PagesButton(Icons.Outlined.Output, stringResource(R.string.tool_extract), enabled, onExtract)
            if (picked < state.pages.size) PagesButton(Icons.Outlined.SelectAll, stringResource(R.string.select_all), enabled, onSelectAll)
        }
    }
}

/** An icon over a word, as in Fill & sign's bottom bar. */
@Composable
private fun PagesButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Column(
        Modifier
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).size(24.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun PagesFailurePanel(failure: PagesFailure, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.organise_pages),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(
                when (failure) {
                    PagesFailure.LOCKED -> R.string.pages_locked
                    PagesFailure.UNREACHABLE -> R.string.fill_unreachable
                    PagesFailure.UNREADABLE -> R.string.fill_unreadable
                },
            ),
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onBack, modifier = Modifier.padding(top = 24.dp)) { Text(stringResource(R.string.back_to_file)) }
    }
}

/**
 * Dragging a page around the grid. The page under the finger follows it; once its middle is over another page, the two
 * swap places in the list. Near the top or bottom edge, the grid scrolls.
 */
private class GridDrag(
    private val grid: LazyGridState,
    private val scope: CoroutineScope,
    private val onMove: (from: Int, to: Int) -> Unit,
) {
    var draggingKey by mutableStateOf<Any?>(null)
        private set

    val scrolls = Channel<Float>(Channel.CONFLATED)

    private var startOffset = Offset.Zero
    private var dragged by mutableStateOf(Offset.Zero)

    /** How far the dragged page is drawn from where the grid has put it now: under the finger. */
    val offset: Offset
        get() = item?.let { startOffset + dragged - it.offset.toOffset() } ?: Offset.Zero

    private val item: LazyGridItemInfo? get() = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggingKey }

    fun start(at: Offset): Boolean {
        val hit = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.contains(at) } ?: return false
        draggingKey = hit.key
        startOffset = hit.offset.toOffset()
        dragged = Offset.Zero
        return true
    }

    fun drag(amount: Offset) {
        dragged += amount
        val current = item ?: return
        val offset = startOffset + dragged - current.offset.toOffset()
        val middle = current.offset.toOffset() + offset + Offset(current.size.width / 2f, current.size.height / 2f)
        val target = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key != draggingKey && it.contains(middle) }
        if (target != null) {
            val from = current.index
            val to = target.index
            // Keep the first visible row in place while the first page moves, or the grid would jump.
            if (from == grid.firstVisibleItemIndex || to == grid.firstVisibleItemIndex) {
                val keep = grid.firstVisibleItemScrollOffset
                scope.launch {
                    grid.scrollToItem(grid.firstVisibleItemIndex, keep)
                    onMove(from, to)
                }
            } else {
                onMove(from, to)
            }
            return
        }
        val top = current.offset.y + offset.y
        val bottom = top + current.size.height
        val edge = grid.layoutInfo.viewportEndOffset
        val scroll = when {
            dragged.y > 0 && bottom > edge -> bottom - edge
            dragged.y < 0 && top < 0 -> top
            else -> 0f
        }
        if (scroll != 0f) scrolls.trySend(scroll)
    }

    fun stop() {
        draggingKey = null
        dragged = Offset.Zero
    }

    private fun LazyGridItemInfo.contains(point: Offset): Boolean =
        point.x >= offset.x && point.x <= offset.x + size.width && point.y >= offset.y && point.y <= offset.y + size.height

    private fun IntOffset.toOffset() = Offset(x.toFloat(), y.toFloat())
}

@Composable
private fun rememberGridDrag(grid: LazyGridState, onMove: (from: Int, to: Int) -> Unit): GridDrag {
    val scope = rememberCoroutineScope()
    val move by rememberUpdatedState(onMove)
    val drag = remember(grid) { GridDrag(grid, scope) { from, to -> move(from, to) } }
    LaunchedEffect(drag) {
        for (amount in drag.scrolls) grid.scrollBy(amount)
    }
    return drag
}
