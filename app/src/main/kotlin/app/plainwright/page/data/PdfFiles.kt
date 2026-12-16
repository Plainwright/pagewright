package app.plainwright.page.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import app.plainwright.page.fill.SafeSave
import app.plainwright.page.fill.SaveTarget
import app.plainwright.page.model.fallbackName
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException

/** What the app holding a file tells us about it. */
data class FileDetails(val name: String, val size: Long?)

/**
 * Talks to Android about the PDFs people hand to PageWright. PageWright has no storage permission:
 * it can only read files that came through the system file picker or "Open with".
 */
class PdfFiles(private val context: Context) {
    private val resolver get() = context.contentResolver

    /**
     * Asks Android to let PageWright open [uri] again after a restart. Not every app allows it. Where the file picker
     * also gave PageWright the right to change the file, that is kept too, so Fill & sign can save into it later.
     */
    fun keepAccess(uri: Uri): Boolean {
        val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
        val write = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        if (hasGrant(uri, write)) {
            try {
                resolver.takePersistableUriPermission(uri, read or write)
                return true
            } catch (_: SecurityException) {
                // Writing was allowed for now only: keep reading.
            }
        }
        return try {
            resolver.takePersistableUriPermission(uri, read)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    /** Gives back the long-term access taken by [keepAccess], once a file leaves Recent files. */
    fun releaseAccess(uri: Uri) {
        val held = resolver.persistedUriPermissions.firstOrNull { it.uri == uri } ?: return
        val flags = (if (held.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
            (if (held.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
        try {
            resolver.releasePersistableUriPermission(uri, flags)
        } catch (_: SecurityException) {
            // Already gone.
        }
    }

    private fun hasGrant(uri: Uri, flag: Int): Boolean =
        context.checkUriPermission(uri, Process.myPid(), Process.myUid(), flag) == PackageManager.PERMISSION_GRANTED

    /**
     * True if PageWright may change the file at [uri] where it is: the app that holds it allowed writing, and the file
     * isn't marked read-only. Files from email and chat usually aren't; files picked with + usually are.
     */
    fun canWrite(uri: Uri): Boolean {
        if (!hasGrant(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)) return false
        if (!DocumentsContract.isDocumentUri(context, uri)) return true
        return try {
            resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_FLAGS), null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use true
                val at = c.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)
                at < 0 || c.isNull(at) || c.getInt(at) and DocumentsContract.Document.FLAG_SUPPORTS_WRITE != 0
            } ?: true
        } catch (_: Exception) {
            true
        }
    }

    /** The file at [uri] as somewhere Fill & sign can save to. */
    fun target(uri: Uri): SaveTarget = UriTarget(uri)

    /** Removes a file PageWright just made with Android's Save screen, after a copy into it failed. */
    fun deleteMade(uri: Uri) {
        try {
            DocumentsContract.deleteDocument(resolver, uri)
        } catch (_: Exception) {
            // Nothing more to do: Android's Save screen shows the file, and the person can delete it there.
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

    /**
     * A file in another app. Writing empties the file first ("wt"); apps that don't offer that get the file opened for
     * reading and writing, and cut to length after the write, so nothing of the old file is left at its end.
     */
    private inner class UriTarget(private val uri: Uri) : SaveTarget {
        override fun write(from: File) {
            val emptied = try {
                resolver.openOutputStream(uri, "wt")
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: FileNotFoundException) {
                null
            } catch (_: UnsupportedOperationException) {
                null
            }
            if (emptied != null) {
                emptied.use { out ->
                    from.inputStream().use { it.copyTo(out) }
                    out.flush()
                    (out as? FileOutputStream)?.fd?.sync()
                }
                return
            }
            val fd = resolver.openFileDescriptor(uri, "rw") ?: throw IOException("Can't open $uri for writing")
            fd.use {
                FileOutputStream(it.fileDescriptor).use { out ->
                    out.channel.truncate(0)
                    from.inputStream().use { input -> input.copyTo(out) }
                    out.flush()
                    out.fd.sync()
                }
            }
        }

        override fun digest(): ByteArray? = try {
            resolver.openInputStream(uri)?.use { SafeSave.digest(it) }
        } catch (_: Exception) {
            null
        }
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
