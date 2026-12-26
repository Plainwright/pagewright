package app.plainwright.page.make

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.io.File
import java.io.IOException

/** Saves pages of a PDF as pictures, where the phone's gallery shows them. An app needs no permission for pictures of its own. */
object PagePictures {
    const val FOLDER = "PageWright"

    /** The longer side of a picture: about 200 dots an inch on A4, sharp enough to read and to print. */
    private const val SIDE = 2400
    private const val QUALITY = 90

    /**
     * Saves [pages] of [file] (counted from 0; null for all) and says after each how far it is. Returns how many were saved, or null
     * if something went wrong; then none are left behind, and neither are they when [onPage] stops it by throwing.
     */
    fun save(resolver: ContentResolver, file: File, name: String, pages: List<Int>?, onPage: (done: Int, total: Int) -> Unit): Int? {
        val made = mutableListOf<Uri>()
        var complete = false
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { pdf ->
                    val wanted = (pages ?: (0 until pdf.pageCount).toList()).filter { it in 0 until pdf.pageCount }
                    wanted.forEachIndexed { i, index ->
                        onPage(i, wanted.size)
                        val picture = pdf.openPage(index).use(::draw)
                        try {
                            made += insert(resolver, picture, pictureName(name, index, pdf.pageCount))
                        } finally {
                            picture.recycle()
                        }
                    }
                    onPage(wanted.size, wanted.size)
                }
            }
            // Shown in the gallery together, once all of them are there.
            made.forEach { resolver.update(it, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null) }
            complete = made.isNotEmpty()
            return made.size.takeIf { complete }
        } catch (_: IOException) {
            return null
        } catch (_: SecurityException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        } catch (_: IllegalStateException) {
            return null
        } catch (_: OutOfMemoryError) {
            return null
        } finally {
            if (!complete) made.forEach { runCatching { resolver.delete(it, null, null) } }
        }
    }

    private fun draw(page: PdfRenderer.Page): Bitmap {
        val scale = SIDE.toFloat() / maxOf(page.width, page.height, 1)
        val bitmap = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        // Paper is white, but a page without a background is see-through.
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
        return bitmap
    }

    private fun insert(resolver: ContentResolver, picture: Bitmap, name: String): Uri {
        val about = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$FOLDER")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), about) ?: throw IOException("No place for the picture")
        val written = try {
            resolver.openOutputStream(uri)?.use { picture.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) } == true
        } catch (_: IOException) {
            false
        }
        if (!written) {
            resolver.delete(uri, null, null)
            throw IOException("Couldn't write the picture")
        }
        return uri
    }

    /** "Report page 03.jpg", with as many digits as the last page has, so the pictures sort in order. */
    fun pictureName(name: String, page: Int, count: Int): String {
        val base = name.trim().let { if (it.endsWith(".pdf", ignoreCase = true)) it.dropLast(4) else it }.trim().ifEmpty { "Document" }
        return "$base page ${(page + 1).toString().padStart(count.toString().length, '0')}.jpg"
    }
}
