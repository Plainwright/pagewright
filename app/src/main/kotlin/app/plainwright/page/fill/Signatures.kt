package app.plainwright.page.fill

import android.content.Context
import java.io.File
import java.io.IOException

/**
 * The signature people draw once and reuse. It is kept in PageWright's private folder on this phone, which other
 * apps can't read, and is never copied to a cloud backup (see res/xml/data_extraction_rules.xml). Delete removes it.
 */
class Signatures(context: Context) {
    private val dir = File(context.filesDir, "signature")
    private val file = File(dir, "signature.txt")

    /** The saved signature, or null if there is none (or the file was damaged). */
    fun load(): Ink? = try {
        if (file.isFile) Ink.decode(file.readText()) else null
    } catch (_: IOException) {
        null
    }

    /** Keeps [ink] as the saved signature, replacing any before. Written to a new file first, then swapped in. */
    fun save(ink: Ink): Boolean = try {
        dir.mkdirs()
        val next = File(dir, "signature.new")
        next.writeText(ink.encode())
        if (!next.renameTo(file)) {
            file.delete()
            next.renameTo(file) || throw IOException("Can't keep the signature")
        }
        true
    } catch (_: IOException) {
        false
    }

    /** Deletes the saved signature from the phone. Signatures already added to PDFs stay in them. */
    fun delete(): Boolean {
        dir.listFiles()?.forEach { it.delete() }
        return !file.exists()
    }
}
