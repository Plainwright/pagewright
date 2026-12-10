package app.plainwright.page.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.util.Size
import androidx.pdf.SandboxedPdfLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.math.roundToInt

/**
 * Small pictures of first pages for Recent files. They are drawn by the PDF library's locked-down helper
 * process, not inside PageWright, and kept in the cache folder, which Android may empty at any time.
 */
class Thumbnails(private val context: Context) {
    private val dir = File(context.cacheDir, "thumbnails")
    private val loader by lazy { SandboxedPdfLoader(context, Dispatchers.IO) }

    /** One file at a time, so opening Recent files doesn't start a dozen documents at once. */
    private val lock = Mutex()

    /**
     * The first page of [uri], [widthPx] wide, or null when it can't be drawn (locked, damaged or out of reach).
     * [size] is part of the cache key, so a file that changed gets a new picture.
     */
    suspend fun firstPage(uri: String, size: Long?, widthPx: Int): Bitmap? = lock.withLock {
        val cached = File(dir, key(uri, size, widthPx))
        withContext(Dispatchers.IO) { if (cached.exists()) BitmapFactory.decodeFile(cached.path) else null }
            ?: draw(Uri.parse(uri), widthPx)?.also { bitmap ->
                withContext(Dispatchers.IO) {
                    try {
                        dir.mkdirs()
                        cached.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    } catch (_: Exception) {
                        // No room in the cache: draw it again next time.
                    }
                }
            }
    }

    private suspend fun draw(uri: Uri, widthPx: Int): Bitmap? = try {
        loader.openDocument(uri).use { document ->
            if (document.pageCount == 0) return null
            val page = document.getPageInfo(0)
            if (page.width <= 0 || page.height <= 0) return null
            val heightPx = (widthPx * page.height / page.width.toFloat()).roundToInt().coerceIn(1, widthPx * 3)
            val drawn = document.getPageBitmapSource(0).use { it.getBitmap(Size(widthPx, heightPx)) }
            onWhite(drawn)
        }
    } catch (_: Exception) {
        null
    }

    /** Pages with no background of their own would show the list behind them. */
    private fun onWhite(page: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
        Canvas(out).apply {
            drawColor(Color.WHITE)
            drawBitmap(page, 0f, 0f, null)
        }
        return out
    }

    private fun key(uri: String, size: Long?, widthPx: Int): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("$uri|$size|$widthPx".toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32) + ".png"
    }
}
