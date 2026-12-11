package app.plainwright.page.widget

import android.content.Context
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.plainwright.page.PageWrightApp
import app.plainwright.page.R
import app.plainwright.page.Requests
import app.plainwright.page.data.RecentFile
import app.plainwright.page.model.Recents
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps PageWright's places on the home screen in step with Recent files: the "Recent PDFs" widget, and the
 * shortcuts to the last few files that show when you long-press PageWright's icon.
 */
object HomeScreenLinks {
    /** Files in the long-press menu, after the fixed "Open a PDF". Launchers show four or five in all. */
    private const val SHORTCUT_FILES = 3

    private val started = AtomicBoolean(false)

    /** The files last given to the launcher, so it is only asked again when they change. */
    private var lastShortcuts: List<Pair<String, String>>? = null

    /** Starts following Recent files, once, for as long as PageWright runs. */
    fun keepInSync(app: PageWrightApp) {
        if (!started.compareAndSet(false, true)) return
        app.saves.launch {
            app.database.recentFiles().observeAll()
                .map { Recents.arrange(it) }
                .distinctUntilChanged()
                .collectLatest { files ->
                    // Wait for a burst of changes (opening a file writes several times) to settle.
                    delay(SETTLE_MS)
                    RecentFilesWidget.refresh(app)
                    updateShortcuts(app, files)
                }
        }
    }

    @Synchronized
    private fun updateShortcuts(context: Context, files: List<RecentFile>) {
        val wanted = files.take(SHORTCUT_FILES).map { it.uri to it.name }
        if (wanted == lastShortcuts) return
        lastShortcuts = wanted
        val shortcuts = wanted.map { (uri, name) ->
            ShortcutInfoCompat.Builder(context, shortcutId(uri))
                .setShortLabel(name)
                .setLongLabel(name)
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_file))
                .setIntent(Requests.openRecent(context, Uri.parse(uri), name))
                .build()
        }
        // The launcher may refuse (too many updates while PageWright is in the background, or no shortcut support):
        // then it is tried again at the next change.
        val accepted = try {
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        } catch (_: Exception) {
            false
        }
        if (!accepted) lastShortcuts = null
    }

    /** Short and stable, and doesn't show the file's address. */
    private fun shortcutId(uri: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uri.toByteArray())
        return "file-" + digest.joinToString("") { "%02x".format(it) }.take(16)
    }

    private const val SETTLE_MS = 500L
}
