package app.plainwright.page.reader

import android.annotation.SuppressLint
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.util.SparseArray
import android.view.View
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.view.PdfView
import androidx.pdf.viewer.fragment.PdfViewerFragment
import app.plainwright.page.model.readingPage
import app.plainwright.page.ui.ReaderViewModel
import kotlinx.coroutines.launch

/**
 * Google's Jetpack PDF viewer, which brings scrolling, zoom, text selection, search and the password prompt.
 * PageWright adds two things: it reports the page being read, and it reopens a file on its last page.
 * The library's own edit button is hidden: PageWright's Fill & sign button sits in its place.
 */
class ReaderFragment : PdfViewerFragment() {
    private val reader: ReaderViewModel by activityViewModels()

    /**
     * False while the file is still being placed on its last page, so the first page flashing past isn't
     * saved as the place the person left off.
     */
    private var reporting = false

    /** The page the file is being moved to when it opens. */
    private var target: Int? = null

    /**
     * The view that shows the pages, from [onPdfViewCreated]. The library's own getter is marked for its own use
     * only, and it throws when there is no view, so PageWright keeps this reference instead.
     */
    private var pages: PdfView? = null

    /**
     * Night mode: the pages in light grey on near black. Only how they are drawn changes; the file and what is printed or
     * shared stay as they are.
     */
    var night = false
        set(value) {
            field = value
            pages?.showNight(value)
        }

    private fun View.showNight(on: Boolean) =
        setLayerType(if (on) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE, if (on) NIGHT_PAINT else null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Turned around or brought back: the viewer restores its own position.
        reporting = savedInstanceState != null
    }

    // Experimental in the library, but the only way to learn which page is on screen.
    @OptIn(ExperimentalPdfApi::class)
    override fun onPdfViewCreated(pdfView: PdfView) {
        super.onPdfViewCreated(pdfView)
        pages = pdfView
        pdfView.showNight(night)
        pdfView.addOnViewportChangedListener(object : PdfView.OnViewportChangedListener {
            override fun onViewportChanged(
                firstVisiblePage: Int,
                visiblePagesCount: Int,
                pageLocations: SparseArray<RectF>,
                zoomLevel: Float,
            ) {
                if (visiblePagesCount <= 0) return
                val pageCount = pdfView.pdfDocument?.pageCount ?: 0
                // The library reuses these rectangles once this call returns, so read the one needed now.
                val lastPageBottom = if (pageCount > 0) pageLocations.get(pageCount - 1)?.bottom else null
                val page = readingPage(firstVisiblePage, visiblePagesCount, pageCount, lastPageBottom, pdfView.height)
                if (!reporting) {
                    val placing = target ?: return
                    if (page != placing && firstVisiblePage != placing) return
                    reporting = true
                }
                val uri = documentUri ?: return
                reader.onPageShown(uri, page)
            }
        })
        // Once the person touches the page, whatever they see is where they are.
        pdfView.addOnGestureStateChangedListener(object : PdfView.OnGestureStateChangedListener {
            override fun onGestureStateChanged(newState: Int) {
                if (newState == PdfView.GESTURE_STATE_INTERACTING) reporting = true
            }
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        pages = null
    }

    override fun onLoadDocumentSuccess(document: PdfDocument) {
        super.onLoadDocumentSuccess(document)
        val uri: Uri = documentUri ?: return
        reader.onLoaded(uri, document.pageCount)
        if (reporting || view == null) return
        viewLifecycleOwner.lifecycleScope.launch {
            val page = reader.startPage(uri)
            val pageView = pages
            if (pageView != null && page in 1 until document.pageCount) {
                target = page
                pageView.scrollToPage(page)
            } else {
                reporting = true
            }
        }
    }

    override fun onLoadDocumentError(error: Throwable) {
        super.onLoadDocumentError(error)
        documentUri?.let { reader.onError(it, error) }
    }

    override fun onRequestImmersiveMode(enterImmersive: Boolean) {
        super.onRequestImmersiveMode(enterImmersive)
        reader.onImmersive(enterImmersive)
    }

    /** Jumps to a page, counted from 0, as "Go to page" asks. Does nothing before the pages are on screen. */
    fun goToPage(page: Int) {
        val pageView = pages ?: return
        reporting = true
        pageView.scrollToPage(page)
    }

    /**
     * No library edit button: it would hand the file to another app. PageWright's own Fill & sign button is shown
     * instead. The library marks this for its own use, but it is the only way to hide that button in this version of it.
     */
    @SuppressLint("RestrictedApi")
    override fun checkAnnotationIntentResolvability(uri: Uri): Boolean = false

    private companion object {
        /**
         * Turns light into dark and dark into light, but keeps each colour's hue: red stays red. White paper becomes near
         * black and black letters a soft white, which is easier on the eyes than full contrast.
         */
        val NIGHT_PAINT = Paint().apply {
            val s = 0.86f
            val base = 18f + 255f * s
            colorFilter = ColorMatrixColorFilter(
                floatArrayOf(
                    0.574f * s, -1.430f * s, -0.144f * s, 0f, base,
                    -0.426f * s, -0.430f * s, -0.144f * s, 0f, base,
                    -0.426f * s, -1.430f * s, 0.856f * s, 0f, base,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }
    }
}
