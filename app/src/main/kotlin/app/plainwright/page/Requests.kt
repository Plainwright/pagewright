package app.plainwright.page

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** What another app, the home-screen widget or a launcher shortcut asked for when it started PageWright. */
sealed interface Request {
    /**
     * PDFs another app handed over, with "Open with" or Share. The first one opens; the others wait in Recent files.
     * The phone's Back then returns to that app.
     */
    data class HandedOver(val uris: List<Uri>) : Request

    /** A file from Recent files, tapped in the widget or a launcher shortcut. [name] is shown if it's gone. */
    data class OpenRecent(val uri: Uri, val name: String?) : Request

    /** The + in the widget, or the "Open a PDF" shortcut: Android's file picker, straight away. */
    data object PickFile : Request
}

object Requests {
    const val ACTION_OPEN_RECENT = "app.plainwright.page.action.OPEN_RECENT"
    const val ACTION_PICK_FILE = "app.plainwright.page.action.PICK_FILE"
    const val EXTRA_NAME = "app.plainwright.page.extra.NAME"

    /** At most this many files from one Share, so a huge selection can't flood Recent files. */
    const val MAX_SHARED = 20

    /** What [intent] asks for, or null if it asks for nothing PageWright does. */
    fun from(intent: Intent?): Request? {
        intent ?: return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> handedOver(listOfNotNull(intent.data))
            Intent.ACTION_SEND -> handedOver(
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)),
            )
            Intent.ACTION_SEND_MULTIPLE -> handedOver(
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.filterNotNull().orEmpty(),
            )
            ACTION_OPEN_RECENT -> intent.data?.takeIf { it.isContent() }?.let {
                Request.OpenRecent(it, intent.getStringExtra(EXTRA_NAME))
            }
            ACTION_PICK_FILE -> Request.PickFile
            else -> null
        }
    }

    /**
     * Only content:// addresses, which come with the sending app's permission for that one file. A file:// address
     * could point at PageWright's own private files, and Share would then pass them on.
     */
    private fun handedOver(uris: List<Uri>): Request? =
        uris.filter { it.isContent() }.distinct().take(MAX_SHARED).takeIf { it.isNotEmpty() }?.let { Request.HandedOver(it) }

    private fun Uri.isContent() = scheme.equals("content", ignoreCase = true)

    /**
     * Opens one of the recent files in PageWright, for the widget and launcher shortcuts. It comes back to the
     * PageWright already open, if there is one, rather than stacking a second copy on top.
     */
    fun openRecent(context: Context, uri: Uri?, name: String?): Intent =
        intent(context, ACTION_OPEN_RECENT).apply {
            if (uri != null) data = uri
            if (name != null) putExtra(EXTRA_NAME, name)
        }

    /** Opens PageWright on Android's file picker. */
    fun pickFile(context: Context): Intent = intent(context, ACTION_PICK_FILE)

    private fun intent(context: Context, action: String): Intent =
        Intent(action)
            .setComponent(ComponentName(context, MainActivity::class.java))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}
