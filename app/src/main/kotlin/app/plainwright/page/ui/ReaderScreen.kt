package app.plainwright.page.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.compose.AndroidFragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.page.PageWrightApp
import app.plainwright.page.R
import app.plainwright.page.model.fileSizeLabel
import app.plainwright.page.reader.ReaderFragment

/** One PDF: the top bar (back, file name, search, ⋯) over Google's PDF viewer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(uri: Uri, vm: ReaderViewModel, onBack: () -> Unit) {
    LaunchedEffect(uri) { vm.open(uri) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var fragment by remember { mutableStateOf<ReaderFragment?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showInfo by rememberSaveable { mutableStateOf(false) }

    fun leave() {
        vm.close()
        onBack()
    }

    BackHandler {
        val f = fragment
        if (f != null && f.isTextSearchActive) f.isTextSearchActive = false else leave()
    }

    Scaffold(
        topBar = {
            AnimatedVisibility(
                visible = !state.immersive || state.error != null,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                TopAppBar(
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
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.share)) },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    enabled = state.error == null,
                                    onClick = {
                                        menuOpen = false
                                        val files = (context.applicationContext as PageWrightApp).files
                                        try {
                                            context.startActivity(files.shareIntent(uri, state.name))
                                        } catch (_: ActivityNotFoundException) {
                                            // No app to share with: nothing to do.
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.file_info)) },
                                    leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        showInfo = true
                                    },
                                )
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        // With the top bar hidden, keep the pages clear of the status bar.
        val content = if (state.immersive && state.error == null) Modifier.statusBarsPadding() else Modifier.padding(padding)
        Box(Modifier.fillMaxSize().then(content)) {
            key(uri) {
                AndroidFragment<ReaderFragment>(modifier = Modifier.fillMaxSize()) { f ->
                    fragment = f
                    if (f.documentUri != uri) f.documentUri = uri
                }
            }
            state.error?.let { error -> ReaderErrorPanel(error, onBack = ::leave) }
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(stringResource(R.string.file_info)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    InfoLine(stringResource(R.string.info_name), state.name)
                    InfoLine(stringResource(R.string.info_size), fileSizeLabel(state.size) ?: stringResource(R.string.unknown))
                    InfoLine(
                        stringResource(R.string.info_pages),
                        state.pageCount?.let { pluralStringResource(R.plurals.pages, it, it) } ?: stringResource(R.string.unknown),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.done)) } },
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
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
