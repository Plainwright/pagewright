package app.plainwright.page.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.compose.AndroidFragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.page.R
import app.plainwright.page.make.MakeViewModel
import app.plainwright.page.model.pageIndexFromInput
import app.plainwright.page.reader.ReaderFragment
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** What the reader says once, when it comes back from Fill & sign. */
enum class ReaderNotice { SAVED_INTO, SAVED_INTO_FIELDS_HIDDEN, SAVED_COPY }

/**
 * One PDF: the top bar (back, file name, search, ⋯) over Google's PDF viewer, and the round Fill & sign button at the
 * bottom right. ⋯ has Fill & sign, Organise pages, Merge with another PDF, Make it smaller, Password, Pages as pictures,
 * Contents and bookmarks, Night mode, Go to page, Share,
 * Print, Save a copy, Add to starred and File info.
 *
 * [onBack] is the ← in the top bar, which goes to Recent files. The phone's Back does the same, unless
 * [onBackToSender] is given: a file another app handed over ("Open with") goes back to that app.
 * [notice] is shown once the file's name is known, then [onNoticeShown] is called.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    uri: Uri,
    vm: ReaderViewModel,
    make: MakeViewModel,
    onBack: () -> Unit,
    onFillSign: () -> Unit,
    onOrganise: () -> Unit,
    onMerge: () -> Unit,
    /** A new PDF made from this one was saved. */
    onMade: (Uri) -> Unit,
    onBackToSender: (() -> Unit)? = null,
    notice: ReaderNotice? = null,
    onNoticeShown: () -> Unit = {},
) {
    LaunchedEffect(uri) { vm.open(uri) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var fragment by remember { mutableStateOf<ReaderFragment?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var showGoTo by rememberSaveable { mutableStateOf(false) }
    var showShrink by rememberSaveable { mutableStateOf(false) }
    var showContents by rememberSaveable { mutableStateOf(false) }
    var showPictures by rememberSaveable { mutableStateOf(false) }
    val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
    val contents by vm.contents.collectAsStateWithLifecycle()
    LaunchedEffect(showContents, uri) { if (showContents) vm.readContents() }
    val night by vm.night.collectAsStateWithLifecycle()
    LaunchedEffect(fragment, night) { fragment?.night = night }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val res = LocalResources.current
    val saveCopy = rememberSaveCopy { name, saved ->
        scope.launch {
            snackbar.showSnackbar(if (saved) res.getString(R.string.copy_saved, name) else res.getString(R.string.copy_failed))
        }
    }

    fun leave() {
        vm.close()
        onBack()
    }

    LaunchedEffect(notice, state.name) {
        if (notice == null || state.name.isEmpty()) return@LaunchedEffect
        onNoticeShown()
        snackbar.showSnackbar(
            when (notice) {
                ReaderNotice.SAVED_INTO -> res.getString(R.string.saved_into, state.name)
                ReaderNotice.SAVED_INTO_FIELDS_HIDDEN -> res.getString(R.string.saved_into_fields_hidden, state.name)
                ReaderNotice.SAVED_COPY -> res.getString(R.string.saved_copy, state.name)
            },
            // The longer note needs time to read.
            duration = if (notice == ReaderNotice.SAVED_INTO_FIELDS_HIDDEN) SnackbarDuration.Long else SnackbarDuration.Short,
        )
    }

    BackHandler {
        val f = fragment
        when {
            f != null && f.isTextSearchActive -> f.isTextSearchActive = false
            // A page still waiting to be saved is saved when the app closes (ReaderViewModel.onCleared).
            onBackToSender != null -> onBackToSender()
            else -> leave()
        }
    }

    val insets = safeInsets
    // How far the top bar is down: 1 in place, 0 slid away while reading.
    val barShown = !state.immersive || state.error != null
    val barDown = animateFloatAsState(if (barShown) 1f else 0f, tween(durationMillis = 220), label = "top bar")
    Scaffold(
        contentWindowInsets = insets,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            // Where PDF apps put their pen: fill in a form, or sign.
            AnimatedVisibility(visible = !state.immersive && state.error == null && state.pageCount != null) {
                FloatingActionButton(
                    onClick = onFillSign,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Outlined.Draw, contentDescription = stringResource(R.string.fill_sign))
                }
            }
        },
        topBar = {
            // Always the same height, so sliding it never resizes the pages below. Slid away, it can't be reached.
            Box(
                Modifier
                    .graphicsLayer { translationY = -size.height * (1f - barDown.value) }
                    .focusProperties { canFocus = barShown }
                    .then(if (barShown) Modifier else Modifier.clearAndSetSemantics {}),
            ) {
                TopAppBar(
                    windowInsets = insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    navigationIcon = {
                        IconButton(onClick = ::leave) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    title = {
                        Text(
                            state.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    actions = {
                        if (state.error == null) {
                            IconButton(onClick = { fragment?.isTextSearchActive = true }) {
                                Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.search))
                            }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                fun pick(action: () -> Unit) {
                                    menuOpen = false
                                    action()
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.fill_sign)) },
                                    leadingIcon = { Icon(Icons.Outlined.Draw, contentDescription = null) },
                                    enabled = state.error == null,
                                    onClick = { pick(onFillSign) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.organise_pages)) },
                                    leadingIcon = { Icon(Icons.Outlined.GridView, contentDescription = null) },
                                    enabled = state.error == null,
                                    onClick = { pick(onOrganise) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.merge_pdf)) },
                                    leadingIcon = { Icon(Icons.Outlined.PostAdd, contentDescription = null) },
                                    enabled = state.error == null,
                                    onClick = { pick(onMerge) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.make_smaller)) },
                                    leadingIcon = { Icon(Icons.Outlined.Compress, contentDescription = null) },
                                    enabled = state.error == null,
                                    onClick = { pick { showShrink = true } },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.password_tool)) },
                                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                    enabled = state.error == null,
                                    onClick = { pick { make.password(uri, state.name) } },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.pages_as_pictures)) },
                                    leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
                                    enabled = state.error == null && state.pageCount != null,
                                    onClick = { pick { showPictures = true } },
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.contents_and_bookmarks)) },
                                    leadingIcon = { Icon(Icons.Outlined.Bookmarks, contentDescription = null) },
                                    enabled = state.error == null && state.pageCount != null,
                                    onClick = { pick { showContents = true } },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.night_mode)) },
                                    leadingIcon = { Icon(Icons.Outlined.DarkMode, contentDescription = null) },
                                    trailingIcon = if (!night) null else { { Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.on)) } },
                                    enabled = state.error == null,
                                    onClick = { pick { vm.setNight(!night) } },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.go_to_page)) },
                                    leadingIcon = { Icon(Icons.Outlined.Numbers, contentDescription = null) },
                                    enabled = state.error == null && (state.pageCount ?: 0) > 1,
                                    onClick = { pick { showGoTo = true } },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.share)) },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    enabled = state.error == null,
                                    onClick = { pick { shareFile(context, uri, state.name) } },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.print)) },
                                    leadingIcon = { Icon(Icons.Outlined.Print, contentDescription = null) },
                                    enabled = state.error == null,
                                    onClick = { pick { make.print(uri, state.name) } },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.save_copy)) },
                                    leadingIcon = { Icon(Icons.Outlined.SaveAlt, contentDescription = null) },
                                    enabled = state.error == null,
                                    onClick = { pick { saveCopy(uri, state.name) } },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(if (state.starred) R.string.unstar else R.string.star)) },
                                    leadingIcon = {
                                        Icon(
                                            if (state.starred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = { pick { vm.setStarred(!state.starred) } },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.file_info)) },
                                    leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                                    onClick = { pick { showInfo = true } },
                                )
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        // With the top bar hidden, keep the pages clear of the status bar, the navigation buttons and the camera
        // cut-out, so the end of the last page and the page handle at the side can always be reached.
        val density = LocalDensity.current
        val barHeight = with(density) { (padding.calculateTopPadding().roundToPx() - insets.getTop(density)).coerceAtLeast(0) }
        Box(Modifier.fillMaxSize().windowInsetsPadding(insets).belowBar(barHeight, barShown) { barDown.value }) {
            key(uri) {
                AndroidFragment<ReaderFragment>(modifier = Modifier.fillMaxSize()) { f ->
                    fragment = f
                    if (f.documentUri != uri) f.documentUri = uri
                }
            }
            state.error?.let { error -> ReaderErrorPanel(error, onBack = ::leave) }
        }
    }

    MakeHost(make, snackbar, onSaved = onMade)
    if (showShrink) {
        ShrinkDialog(
            onPick = { showShrink = false; make.shrink(uri, state.name, it) },
            onDismiss = { showShrink = false },
        )
    }
    if (showPictures) {
        PicturesDialog(
            page = state.page,
            pageCount = state.pageCount ?: 1,
            onPick = { showPictures = false; make.pictures(uri, state.name, it) },
            onDismiss = { showPictures = false },
        )
    }
    if (showContents) {
        ContentsSheet(
            page = state.page,
            bookmarks = bookmarks,
            contents = contents,
            onGo = { page ->
                showContents = false
                fragment?.goToPage(page)
            },
            onBookmark = vm::bookmark,
            onRemove = vm::removeBookmark,
            onDismiss = { showContents = false },
        )
    }
    if (showInfo) {
        FileInfoDialog(state.name, state.size, state.pageCount, onDismiss = { showInfo = false })
    }
    val count = state.pageCount
    if (showGoTo && count != null) {
        GoToPageDialog(
            current = state.page + 1,
            pageCount = count,
            onGo = { index ->
                showGoTo = false
                fragment?.goToPage(index)
            },
            onDismiss = { showGoTo = false },
        )
    }
}

/**
 * Keeps the pages just under a top bar of [barHeight] pixels while it slides; [barDown] is 1 with the bar in place and
 * 0 with it away. The pages only move while it slides. They get their new height once: before the bar leaves, or when it
 * has arrived. Resizing the PDF view on every frame made it stutter at the top of page 1.
 */
private fun Modifier.belowBar(barHeight: Int, barShown: Boolean, barDown: () -> Float): Modifier = layout { measurable, constraints ->
    val inPlace = barShown && barDown() == 1f
    val height = (constraints.maxHeight - if (inPlace) barHeight else 0).coerceAtLeast(0)
    val pages = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(constraints.maxWidth, constraints.maxHeight) { pages.place(0, (barHeight * barDown()).roundToInt()) }
}

/** Asks for a page number, 1 to [pageCount], and goes there. */
@Composable
private fun GoToPageDialog(current: Int, pageCount: Int, onGo: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val index = pageIndexFromInput(text, pageCount)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.go_to_page)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { new -> text = new.filter { it.isDigit() }.take(6) },
                modifier = Modifier.focusRequester(focus),
                label = { Text(stringResource(R.string.page_number)) },
                placeholder = { Text(current.toString()) },
                supportingText = { Text(stringResource(R.string.page_range, pageCount)) },
                isError = text.isNotEmpty() && index == null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { index?.let(onGo) }),
            )
        },
        confirmButton = {
            TextButton(onClick = { index?.let(onGo) }, enabled = index != null) { Text(stringResource(R.string.go)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ReaderErrorPanel(error: ReaderError, onBack: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.cant_open_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(
                    when (error) {
                        ReaderError.UNREACHABLE -> R.string.cant_open_unreachable
                        ReaderError.UNREADABLE -> R.string.cant_open_unreadable
                    },
                ),
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Row(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalArrangement = Arrangement.Center) {
                Button(onClick = onBack) { Text(stringResource(R.string.back_to_recents)) }
            }
        }
    }
}
