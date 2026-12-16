package app.plainwright.page.fill

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import kotlin.math.roundToInt

/**
 * Pictures of the pages for Fill & sign, drawn by Android's own PDF code from PageWright's private copy of the file.
 * Android's code draws one page at a time, so every picture is drawn on one background thread. The pictures shown
 * last are kept in memory, so scrolling back is instant.
 */
class PageImages(file: File, private val pages: List<PageGeometry>) : Closeable {
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val thread = Dispatchers.IO.limitedParallelism(1)

    private val memory = object : LruCache<Pair<Int, Int>, Bitmap>(memoryBytes()) {
        override fun sizeOf(key: Pair<Int, Int>, value: Bitmap): Int = value.byteCount
    }

    @Volatile
    private var closed = false

    /** Page [index], [widthPx] wide, or null if it can't be drawn. */
    suspend fun page(index: Int, widthPx: Int): Bitmap? {
        val key = index to widthPx
        memory.get(key)?.let { return it }
        return withContext(thread) {
            memory.get(key) ?: draw(index, widthPx)?.also { memory.put(key, it) }
        }
    }

    private fun draw(index: Int, widthPx: Int): Bitmap? {
        if (closed || index !in 0 until renderer.pageCount || widthPx <= 0) return null
        val geometry = pages.getOrNull(index) ?: return null
        if (geometry.width <= 0f || geometry.height <= 0f) return null
        return try {
            renderer.openPage(index).use { page ->
                val scale = widthPx / geometry.width
                val heightPx = (geometry.height * scale).roundToInt().coerceIn(1, widthPx * 4)
                val bitmap = createBitmap(widthPx, heightPx)
                bitmap.eraseColor(Color.WHITE)
                // Android sizes the page in whole points; stretch it to the exact size the boxes on it are placed by.
                val matrix = Matrix().apply { setScale(widthPx / page.width.toFloat(), heightPx / page.height.toFloat()) }
                page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            memory.evictAll()
            null
        }
    }

    override fun close() {
        closed = true
        memory.evictAll()
        // Close on the drawing thread, once the page being drawn (if any) is done.
        CoroutineScope(SupervisorJob() + thread).launch {
            try {
                renderer.close()
                fd.close()
            } catch (_: Exception) {
                // Already closed.
            }
        }
    }

    private companion object {
        /** An eighth of what the app may use, and at most 64 MB: about eight phone-wide pages. */
        fun memoryBytes(): Int = (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(64L * 1024 * 1024).toInt()
    }
}
