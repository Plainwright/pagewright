package app.plainwright.page.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.util.LruCache
import android.util.Size
import androidx.pdf.SandboxedPdfLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

/**
 * Small pictures of first pages for Recent files. They are drawn by the PDF library's locked-down helper
 * process, not inside PageWright, and kept in the cache folder, which Android may empty at any time.
 * Pictures already shown stay in memory too, so scrolling back up the list shows them at once.
 */
class Thumbnails(private val context: Context) {
    private val dir = File(context.cacheDir, "thumbnails")
    private val loader by lazy { SandboxedPdfLoader(context, Dispatchers.IO) }

    /** One file drawn at a time, so opening Recent files doesn't start a dozen documents at once. */
    private val drawing = Mutex()

    private val memory = object : LruCache<String, Bitmap>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    /** Files that couldn't be drawn (locked, damaged, too slow) since PageWright started: not tried again. */
    private val failed: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** The picture of [uri]'s first page if it is already in memory, so a row can show it without waiting. */
    fun inMemory(uri: String, size: Long?, widthPx: Int): Bitmap? = memory.get(key(uri, size, widthPx))

    /**
     * The first page of [uri], [widthPx] wide, or null when it can't be drawn (locked, damaged or out of reach).
     * [size] is part of the cache key, so a file that changed gets a new picture.
     */
    suspend fun firstPage(uri: String, size: Long?, widthPx: Int): Bitmap? {
        val key = key(uri, size, widthPx)
        memory.get(key)?.let { return it }
        if (key in failed) return null
        val cached = File(dir, key)
        // Pictures drawn before don't wait for another file that is being drawn.
        withContext(Dispatchers.IO) { if (cached.exists()) BitmapFactory.decodeFile(cached.path) else null }
            ?.let { return it.also { memory.put(key, it) } }
        val drawn = drawing.withLock {
            // Another row for the same file may have drawn it while this one waited.
            memory.get(key) ?: withTimeoutOrNull(DRAW_TIMEOUT_MS) { draw(Uri.parse(uri), widthPx) }
        }
        if (drawn == null) {
            failed += key
            return null
        }
        if (memory.get(key) !== drawn) {
            memory.put(key, drawn)
            withContext(Dispatchers.IO) {
                try {
                    dir.mkdirs()
                    cached.outputStream().use { drawn.compress(Bitmap.CompressFormat.PNG, 100, it) }
                } catch (_: Exception) {
                    // No room in the cache: draw it again next time.
                }
            }
        }
        return drawn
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
    } catch (e: CancellationException) {
        // The row scrolled away, or drawing took too long: not a sign that the file is broken.
        throw e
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

    private companion object {
        /** About 60 rows' pictures. */
        const val MEMORY_BYTES = 8 * 1024 * 1024

        /** A file that takes longer than this to draw keeps its PDF mark, and the files below it get their turn. */
        const val DRAW_TIMEOUT_MS = 15_000L
    }
}
