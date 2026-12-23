package app.plainwright.page

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import app.plainwright.common.about.AboutPlainwrightScreen
import app.plainwright.common.theme.PlainwrightTheme
import app.plainwright.page.data.RecentFile
import app.plainwright.page.fill.FillViewModel
import app.plainwright.page.make.MakeViewModel
import app.plainwright.page.pages.PagesViewModel
import app.plainwright.page.ui.FillScreen
import app.plainwright.page.ui.HomeViewModel
import app.plainwright.page.ui.PagesScreen
import app.plainwright.page.ui.ReaderNotice
import app.plainwright.page.ui.ReaderScreen
import app.plainwright.page.ui.ReaderViewModel
import app.plainwright.page.ui.RecentFilesScreen
import app.plainwright.page.widget.HomeScreenLinks

/** PageWright's colour: red, with white text on top of it. */
val PageRed = Color(0xFFDC2626)

/**
 * Where the app is: Recent files, About, one PDF ("reader/<encoded content address>"), Fill & sign for one PDF
 * ("fill/<encoded content address>") or Organise pages for one PDF ("pages/…", or "merge/…" to start by picking a PDF
 * to merge).
 */
private object Routes {
    const val HOME = "home"
    const val ABOUT = "about"
    private const val READER = "reader/"
    private const val FILL = "fill/"
    fun reader(uri: Uri) = READER + Uri.encode(uri.toString())
    fun readerUri(route: String): Uri? = if (route.startsWith(READER)) Uri.parse(Uri.decode(route.removePrefix(READER))) else null
    fun fill(uri: Uri) = FILL + Uri.encode(uri.toString())
    fun fillUri(route: String): Uri? = if (route.startsWith(FILL)) Uri.parse(Uri.decode(route.removePrefix(FILL))) else null
    private const val PAGES = "pages/"
    private const val MERGE = "merge/"
    fun pages(uri: Uri, merge: Boolean = false) = (if (merge) MERGE else PAGES) + Uri.encode(uri.toString())
    fun pagesUri(route: String): Uri? = listOf(PAGES, MERGE).firstOrNull { route.startsWith(it) }?.let {
        Uri.parse(Uri.decode(route.removePrefix(it)))
    }
    fun pagesMerge(route: String): Boolean = route.startsWith(MERGE)
}

/** A FragmentActivity, because the PDF viewer is a Fragment hosted inside Compose. */
class MainActivity : FragmentActivity() {
    /** What another app, the widget or a shortcut asked for, waiting to be done. */
    private var incoming by mutableStateOf<Request?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        (application as PageWrightApp).leftoversDeleted
        HomeScreenLinks.keepInSync(application as PageWrightApp)
        if (savedInstanceState == null) incoming = Requests.from(intent)
        setContent {
            PlainwrightTheme(accent = PageRed, onAccent = Color.White) {
                val home: HomeViewModel = viewModel()
                val reader: ReaderViewModel = viewModel()
                val fill: FillViewModel = viewModel()
                val pages: PagesViewModel = viewModel()
                val make: MakeViewModel = viewModel()
                var route by rememberSaveable { mutableStateOf(Routes.HOME) }
                var notice by rememberSaveable { mutableStateOf<ReaderNotice?>(null) }
                // True while the reader shows a file another app handed over: the phone's Back returns to that app.
                var handedOver by rememberSaveable { mutableStateOf(false) }
                var missing by remember { mutableStateOf<RecentFile?>(null) }

                fun read(uri: Uri, fromOtherApp: Boolean) {
                    handedOver = fromOtherApp
                    route = Routes.reader(uri)
                }

                fun goHome() {
                    if (Routes.readerUri(route) != null) reader.close()
                    if (Routes.pagesUri(route) != null) pages.close()
                    handedOver = false
                    route = Routes.HOME
                }

                val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) home.open(uri, keepAccess = true) { read(it, fromOtherApp = false) }
                }

                /** Opens a new PDF just saved, of photos or a smaller copy. */
                fun openMade(made: Uri) {
                    reader.close()
                    notice = ReaderNotice.SAVED_COPY
                    home.open(made, keepAccess = true) { read(it, fromOtherApp = false) }
                }

                val request = incoming
                LaunchedEffect(request) {
                    incoming = null
                    when (request) {
                        null -> Unit
                        is Request.HandedOver -> home.openAll(request.uris) { read(it, fromOtherApp = true) }
                        is Request.OpenRecent -> home.reopen(
                            request.uri,
                            request.name,
                            then = { read(it, fromOtherApp = false) },
                            missing = {
                                goHome()
                                missing = it
                            },
                        )
                        Request.PickFile -> {
                            goHome()
                            picker.launch(arrayOf(PDF))
                        }
                    }
                }

                val readerUri = Routes.readerUri(route)
                val fillUri = Routes.fillUri(route)
                val pagesUri = Routes.pagesUri(route)
                when {
                    readerUri != null -> ReaderScreen(
                        uri = readerUri,
                        vm = reader,
                        make = make,
                        onMade = ::openMade,
                        onBack = {
                            handedOver = false
                            route = Routes.HOME
                        },
                        onFillSign = { route = Routes.fill(readerUri) },
                        onOrganise = { route = Routes.pages(readerUri) },
                        onMerge = { route = Routes.pages(readerUri, merge = true) },
                        onBackToSender = if (handedOver) ({ finish() }) else null,
                        notice = notice,
                        onNoticeShown = { notice = null },
                    )
                    // Fill & sign returns to reading: the same file, or the filled-in copy just saved.
                    fillUri != null -> FillScreen(
                        uri = fillUri,
                        vm = fill,
                        onClose = { route = Routes.reader(fillUri) },
                        onSavedInto = { saved, filledFields ->
                            // The reader reads the file afresh, and Recent files picks up its new size.
                            reader.close()
                            // Before Android 15 the reader draws no form fields, so the answers just saved don't show.
                            notice = if (filledFields && Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                                ReaderNotice.SAVED_INTO_FIELDS_HIDDEN
                            } else {
                                ReaderNotice.SAVED_INTO
                            }
                            home.open(saved, keepAccess = false) { route = Routes.reader(it) }
                        },
                        onSavedCopy = { copy ->
                            reader.close()
                            notice = ReaderNotice.SAVED_COPY
                            home.open(copy, keepAccess = true) { route = Routes.reader(it) }
                        },
                    )
                    // Organise pages never changes the file: what it saves is a new PDF, which then opens in the reader.
                    pagesUri != null -> PagesScreen(
                        uri = pagesUri,
                        vm = pages,
                        startWithMerge = Routes.pagesMerge(route),
                        onClose = { route = Routes.reader(pagesUri) },
                        onSaved = { copy ->
                            reader.close()
                            notice = ReaderNotice.SAVED_COPY
                            home.open(copy, keepAccess = true) { route = Routes.reader(it) }
                        },
                        onExtracted = { copy -> home.open(copy, keepAccess = true) {} },
                    )
                    route == Routes.ABOUT -> {
                        BackHandler { route = Routes.HOME }
                        AboutPlainwrightScreen(
                            appName = getString(R.string.app_name),
                            versionName = BuildConfig.VERSION_NAME,
                            repo = "pagewright",
                            onBack = { route = Routes.HOME },
                        )
                    }
                    else -> RecentFilesScreen(
                        vm = home,
                        make = make,
                        onMade = ::openMade,
                        onOpenFile = { picker.launch(arrayOf(PDF)) },
                        onOpen = { file -> home.reopen(file, then = { read(it, fromOtherApp = false) }, missing = { missing = it }) },
                        missing = missing,
                        onMissingDismissed = { missing = null },
                        onAbout = { route = Routes.ABOUT },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Requests.from(intent)?.let { incoming = it }
    }

    private companion object {
        const val PDF = "application/pdf"
    }
}
