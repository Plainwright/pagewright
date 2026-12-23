package app.plainwright.page.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.plainwright.page.R
import app.plainwright.page.data.RecentFile
import app.plainwright.page.data.Thumbnails
import app.plainwright.page.make.MakeViewModel
import app.plainwright.page.model.DayLabel
import app.plainwright.page.model.OpenedLabel
import app.plainwright.page.model.dateText
import app.plainwright.page.model.fileSizeLabel
import app.plainwright.page.model.openedLabel
import app.plainwright.page.model.pageProgress
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The first screen: Recent and Starred tabs over the files opened before, and a + button to open another. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentFilesScreen(
    vm: HomeViewModel,
    make: MakeViewModel,
    /** A new PDF made of photos was saved. */
    onMade: (Uri) -> Unit,
    onOpenFile: () -> Unit,
    onOpen: (RecentFile) -> Unit,
    missing: RecentFile?,
    onMissingDismissed: () -> Unit,
    onAbout: () -> Unit,
) {
    val list by vm.list.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    // Only a search the person just opened brings up the keyboard, not one still open after reading a file.
    var searchJustOpened by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<RecentFile?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val res = LocalResources.current
    val now by rememberNow()
    val insets = safeInsets
    val barInsets = insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val saveCopy = rememberSaveCopy { name, saved ->
        scope.launch {
            snackbar.showSnackbar(if (saved) res.getString(R.string.copy_saved, name) else res.getString(R.string.copy_failed))
        }
    }

    val photosToPdf = rememberPhotosToPdf(make) { scope.launch { snackbar.showSnackbar(res.getString(R.string.no_file_picker)) } }

    fun closeSearch() {
        searching = false
        searchJustOpened = false
        vm.setQuery("")
    }
    BackHandler(enabled = searching) { closeSearch() }

    fun remove(file: RecentFile) {
        vm.remove(file)
        scope.launch {
            var undo = false
            try {
                undo = snackbar.showSnackbar(
                    res.getString(R.string.removed_from_recents, file.name),
                    res.getString(R.string.undo),
                    duration = SnackbarDuration.Short,
                ) == SnackbarResult.ActionPerformed
            } finally {
                // Also when the message is cut short by opening a file: the removal then stands.
                if (undo) vm.restore(file) else vm.forget(file)
            }
        }
    }

    Scaffold(
        contentWindowInsets = insets,
        topBar = {
            if (searching) {
                SearchBar(
                    query = query,
                    onQuery = vm::setQuery,
                    onClose = ::closeSearch,
                    focusFirst = searchJustOpened,
                    windowInsets = barInsets,
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(R.string.app_name),
                            modifier = Modifier.semantics { heading() },
                            fontWeight = FontWeight.ExtraBold,
                        )
                    },
                    windowInsets = barInsets,
                    actions = {
                        IconButton(onClick = {
                            searchJustOpened = true
                            searching = true
                        }) {
                            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.search_files))
                        }
                        IconButton(onClick = photosToPdf) {
                            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = stringResource(R.string.photos_to_pdf))
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.photos_to_pdf)) },
                                    leadingIcon = { Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        photosToPdf()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.about_app)) },
                                    onClick = {
                                        menuOpen = false
                                        onAbout()
                                    },
                                )
                            }
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenFile,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.open_file))
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryScrollableTabRow(
                selectedTabIndex = tab.ordinal,
                edgePadding = 4.dp,
                containerColor = Color.Transparent,
                divider = { HorizontalDivider() },
            ) {
                HomeTab.entries.forEach { t ->
                    Tab(
                        selected = t == tab,
                        onClick = { vm.setTab(t) },
                        text = {
                            Text(
                                stringResource(if (t == HomeTab.RECENT) R.string.tab_recent else R.string.tab_starred),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (t == tab) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        selectedContentColor = MaterialTheme.colorScheme.onSurface,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val current = list
            when {
                current == null -> Box(Modifier.fillMaxSize())
                current.files.isEmpty() -> EmptyState(
                    title = when {
                        query.isNotBlank() -> stringResource(R.string.no_matches, query.trim())
                        tab == HomeTab.STARRED -> stringResource(R.string.empty_starred_title)
                        else -> stringResource(R.string.empty_title)
                    },
                    body = when {
                        query.isNotBlank() -> null
                        tab == HomeTab.STARRED -> stringResource(R.string.empty_starred_body)
                        else -> stringResource(R.string.empty_body)
                    },
                    starred = tab == HomeTab.STARRED && query.isBlank(),
                )
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    ) {
                        items(current.files, key = { it.uri }) { file ->
                            RecentFileRow(
                                file = file,
                                now = now,
                                thumbnails = vm.thumbnails,
                                onClick = { onOpen(file) },
                                onShare = { shareFile(context, Uri.parse(file.uri), file.name) },
                                onSaveCopy = { saveCopy(Uri.parse(file.uri), file.name) },
                                onStar = { vm.setStarred(file, !file.starred) },
                                onInfo = { info = file },
                                onRemove = { remove(file) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    MakeHost(make, snackbar, onSaved = onMade)

    info?.let { file -> FileInfoDialog(file.name, file.size, file.pageCount, onDismiss = { info = null }) }

    if (missing != null) {
        AlertDialog(
            onDismissRequest = onMissingDismissed,
            title = { Text(stringResource(R.string.missing_title)) },
            text = { Text(stringResource(R.string.missing_body, missing.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onMissingDismissed()
                    remove(missing)
                }) { Text(stringResource(R.string.remove_from_recents)) }
            },
            dismissButton = {
                TextButton(onClick = onMissingDismissed) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** The top bar while searching. [focusFirst] puts the cursor in the field and brings up the keyboard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(
    query: String,
    onQuery: (String) -> Unit,
    onClose: () -> Unit,
    focusFirst: Boolean,
    windowInsets: WindowInsets,
) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { if (focusFirst) focus.requestFocus() }
    TopAppBar(
        windowInsets = windowInsets,
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.close_search))
            }
        },
        title = {
            TextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(stringResource(R.string.search_files_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                // The list already filters as you type, so the keyboard's search key just puts the keyboard away.
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                        }
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentFileRow(
    file: RecentFile,
    now: Long,
    thumbnails: Thumbnails,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onSaveCopy: () -> Unit,
    onStar: () -> Unit,
    onInfo: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onClickLabel = stringResource(R.string.open),
                onLongClick = { menuOpen = true },
                onLongClickLabel = stringResource(R.string.file_options, file.name),
            )
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumbnail(file, thumbnails)
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    file.name,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (file.starred) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = stringResource(R.string.starred),
                        modifier = Modifier.padding(start = 4.dp).size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Icon(
                    Icons.Outlined.PhoneAndroid,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    metaLine(file, now),
                    modifier = Modifier.padding(start = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val progress = pageProgress(file.lastPage, file.pageCount)
            if (progress != null && progress.count > 1) {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        // "Page 3 of 12" next to it says the same, so TalkBack reads it once.
                        modifier = Modifier.weight(1f).height(3.dp).clearAndSetSemantics {},
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {},
                        gapSize = 0.dp,
                    )
                    Text(
                        stringResource(R.string.page_of, progress.page, progress.count),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.file_options, file.name))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                fun pick(action: () -> Unit) {
                    menuOpen = false
                    action()
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.share)) },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                    onClick = { pick(onShare) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.save_copy)) },
                    leadingIcon = { Icon(Icons.Outlined.SaveAlt, contentDescription = null) },
                    onClick = { pick(onSaveCopy) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(if (file.starred) R.string.unstar else R.string.star)) },
                    leadingIcon = {
                        Icon(if (file.starred) Icons.Filled.Star else Icons.Outlined.StarOutline, contentDescription = null)
                    },
                    onClick = { pick(onStar) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.file_info)) },
                    leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                    onClick = { pick(onInfo) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.remove_from_recents)) },
                    leadingIcon = { Icon(Icons.Outlined.RemoveCircleOutline, contentDescription = null) },
                    onClick = { pick(onRemove) },
                )
            }
        }
    }
}

/** The first page, drawn small; a PDF mark until it is ready, or if it can't be drawn. */
@Composable
private fun Thumbnail(file: RecentFile, thumbnails: Thumbnails) {
    val widthPx = with(LocalDensity.current) { 44.dp.roundToPx() }
    // A picture already in memory shows straight away, without the PDF mark blinking in first.
    val shown = remember(file.uri, file.size, widthPx) { thumbnails.inMemory(file.uri, file.size, widthPx) }
    val bitmap by produceState(shown, file.uri, file.size, widthPx) {
        value = thumbnails.firstPage(file.uri, file.size, widthPx)
    }
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .width(44.dp)
            .height(56.dp)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .background(if (bitmap != null) Color.White else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        val page = bitmap
        if (page != null) {
            Image(
                page.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
            )
        } else {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/**
 * The time now, moved on every minute while the screen is in view and again when the person comes back to it,
 * so "Just now" and "12 min ago" stay true.
 */
@Composable
private fun rememberNow(): State<Long> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(System.currentTimeMillis(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = System.currentTimeMillis()
                delay(60_000)
            }
        }
    }
}

/** "PDF · Just now · 576.3 KB": type, when it was opened, and size if known. */
@Composable
private fun metaLine(file: RecentFile, now: Long): String {
    val opened = when (val label = openedLabel(file.lastOpened, now)) {
        OpenedLabel.JustNow -> stringResource(R.string.just_now)
        is OpenedLabel.MinutesAgo -> stringResource(R.string.minutes_ago, label.minutes)
        is OpenedLabel.On -> when (label.day) {
            DayLabel.Today -> stringResource(R.string.today)
            DayLabel.Yesterday -> stringResource(R.string.yesterday)
            else -> label.day.dateText().orEmpty()
        }
    }
    return listOfNotNull(stringResource(R.string.type_pdf), opened, fileSizeLabel(file.size)).joinToString(" · ")
}

@Composable
private fun EmptyState(title: String, body: String?, starred: Boolean) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            if (starred) Icons.Outlined.StarOutline else Icons.Outlined.PictureAsPdf,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            title,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Text(
                body,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}
