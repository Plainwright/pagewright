package app.plainwright.page.reader

import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.util.SparseArray
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.view.PdfView
import androidx.pdf.viewer.fragment.PdfViewerFragment
import app.plainwright.page.ui.ReaderViewModel
import kotlinx.coroutines.launch

/**
 * Google's Jetpack PDF viewer, which brings scrolling, zoom, text selection, search and the password prompt.
 * PageWright adds two things: it reports the page being read, and it reopens a file on its last page.
 * Marking up is left out until PageWright has its own tools for it.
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Turned around or brought back: the viewer restores its own position.
        reporting = savedInstanceState != null
    }

    // Experimental in the library, but the only way to learn which page is on screen.
    @OptIn(ExperimentalPdfApi::class)
    override fun onPdfViewCreated(pdfView: PdfView) {
        super.onPdfViewCreated(pdfView)
        pdfView.addOnViewportChangedListener(object : PdfView.OnViewportChangedListener {
            override fun onViewportChanged(
                firstVisiblePage: Int,
                visiblePagesCount: Int,
                pageLocations: SparseArray<RectF>,
                zoomLevel: Float,
            ) {
                if (!reporting) {
                    if (target == null || firstVisiblePage != target) return
                    reporting = true
                }
                val uri = documentUri ?: return
                if (visiblePagesCount > 0) reader.onPageShown(uri, firstVisiblePage)
            }
        })
        // Once the person touches the page, whatever they see is where they are.
        pdfView.addOnGestureStateChangedListener(object : PdfView.OnGestureStateChangedListener {
            override fun onGestureStateChanged(newState: Int) {
                if (newState == PdfView.GESTURE_STATE_INTERACTING) reporting = true
            }
        })
    }

    override fun onLoadDocumentSuccess(document: PdfDocument) {
        super.onLoadDocumentSuccess(document)
        val uri: Uri = documentUri ?: return
        reader.onLoaded(uri, document.pageCount)
        if (reporting) return
        viewLifecycleOwner.lifecycleScope.launch {
            val page = reader.startPage(uri)
            if (page in 1 until document.pageCount) {
                target = page
                pdfView.scrollToPage(page)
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

    /** Jumps to a page, counted from 0, as "Go to page" asks. */
    fun goToPage(page: Int) {
        reporting = true
        pdfView.scrollToPage(page)
    }

    /** No edit button: marking up and signing come in a later version. */
    override fun checkAnnotationIntentResolvability(uri: Uri): Boolean = false
}
