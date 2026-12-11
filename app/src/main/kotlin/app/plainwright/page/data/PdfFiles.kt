package app.plainwright.page.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import app.plainwright.page.model.fallbackName

/** What the app holding a file tells us about it. */
data class FileDetails(val name: String, val size: Long?)

/**
 * Talks to Android about the PDFs people hand to PageWright. PageWright has no storage permission:
 * it can only read files that came through the system file picker or "Open with".
 */
class PdfFiles(private val context: Context) {
    private val resolver get() = context.contentResolver

    /** Asks Android to let PageWright open [uri] again after a restart. Not every app allows it. */
    fun keepAccess(uri: Uri): Boolean = try {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        true
    } catch (_: SecurityException) {
        false
    }

    /** Gives back the long-term access taken by [keepAccess], once a file leaves Recent files. */
    fun releaseAccess(uri: Uri) {
        if (resolver.persistedUriPermissions.any { it.uri == uri }) {
            try {
                resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Already gone.
            }
        }
    }

    /** True if the file is still there and PageWright may still read it. */
    fun canRead(uri: Uri): Boolean = try {
        resolver.openFileDescriptor(uri, "r")?.use { true } ?: false
    } catch (_: Exception) {
        false
    }

    fun details(uri: Uri): FileDetails {
        var name: String? = null
        var size: Long? = null
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameAt = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeAt = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameAt >= 0 && !c.isNull(nameAt)) name = c.getString(nameAt)
                    if (sizeAt >= 0 && !c.isNull(sizeAt)) size = c.getLong(sizeAt)
                }
            }
        } catch (_: Exception) {
            // Some apps refuse the question; fall back to what the address says.
        }
        return FileDetails(name?.takeIf { it.isNotBlank() } ?: fallbackName(uri.lastPathSegment), size)
    }

    /**
     * Copies [from] into [to], a new file the person just made with Android's own Save screen. If the copy fails
     * half-way, the unfinished file is removed again. True if the copy is complete.
     */
    fun copy(from: Uri, to: Uri): Boolean {
        val done = try {
            resolver.openInputStream(from)?.use { input ->
                resolver.openOutputStream(to, "w")?.use { output ->
                    input.copyTo(output)
                    true
                }
            } ?: false
        } catch (_: Exception) {
            false
        }
        if (!done) {
            try {
                DocumentsContract.deleteDocument(resolver, to)
            } catch (_: Exception) {
                // Nothing more to do: Android's Save screen shows the file, and the person can delete it there.
            }
        }
        return done
    }

    /** Android's share sheet, with read access to this one file for the app the person picks. */
    fun shareIntent(uri: Uri, name: String): Intent {
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newUri(resolver, name, uri)
        return Intent.createChooser(send, null)
    }
}
