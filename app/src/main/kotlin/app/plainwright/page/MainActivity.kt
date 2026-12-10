package app.plainwright.page

import android.content.Intent
import android.net.Uri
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
import app.plainwright.page.ui.HomeViewModel
import app.plainwright.page.ui.ReaderScreen
import app.plainwright.page.ui.ReaderViewModel
import app.plainwright.page.ui.RecentFilesScreen

/** PageWright's colour: red, with white text on top of it. */
val PageRed = Color(0xFFDC2626)

/** Where the app is: Recent files, About, or one PDF ("reader/<encoded content address>"). */
private object Routes {
    const val HOME = "home"
    const val ABOUT = "about"
    private const val READER = "reader/"
    fun reader(uri: Uri) = READER + Uri.encode(uri.toString())
    fun readerUri(route: String): Uri? = if (route.startsWith(READER)) Uri.parse(Uri.decode(route.removePrefix(READER))) else null
}

/** A FragmentActivity, because the PDF viewer is a Fragment hosted inside Compose. */
class MainActivity : FragmentActivity() {
    /** A PDF handed over by another app ("Open with"), waiting to be opened. */
    private var incoming by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) incoming = pdfFrom(intent)
        setContent {
            PlainwrightTheme(accent = PageRed, onAccent = Color.White) {
                val home: HomeViewModel = viewModel()
                val reader: ReaderViewModel = viewModel()
                var route by rememberSaveable { mutableStateOf(Routes.HOME) }
                var missing by remember { mutableStateOf<RecentFile?>(null) }

                val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) home.open(uri, keepAccess = true) { route = Routes.reader(it) }
                }

                val handed = incoming
                LaunchedEffect(handed) {
                    if (handed != null) {
                        incoming = null
                        home.open(handed, keepAccess = true) { route = Routes.reader(it) }
                    }
                }

                val readerUri = Routes.readerUri(route)
                when {
                    readerUri != null -> ReaderScreen(uri = readerUri, vm = reader, onBack = { route = Routes.HOME })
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
                        onOpenFile = { picker.launch(arrayOf(PDF)) },
                        onOpen = { file -> home.reopen(file, then = { route = Routes.reader(it) }, missing = { missing = it }) },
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
        pdfFrom(intent)?.let { incoming = it }
    }

    private fun pdfFrom(intent: Intent?): Uri? =
        intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data

    private companion object {
        const val PDF = "application/pdf"
    }
}
