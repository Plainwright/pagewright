package app.plainwright.page.make

import android.app.Activity
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.concurrent.thread

/** Prints a PDF through Android's own print screen, where the person picks the printer, the pages and the copies. */
object PrintPdf {
    /** How many pages Android can print of [file], PageWright's private copy, or null if it can't, as when it is locked. */
    fun pages(file: File): Int? = try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { PdfRenderer(it).use { pdf -> pdf.pageCount } }
    } catch (_: Exception) {
        null
    }

    /** False when the phone can't print at all. */
    fun print(activity: Activity, file: File, name: String, pages: Int): Boolean {
        val manager = activity.getSystemService(PrintManager::class.java) ?: return false
        return try {
            manager.print(name, Adapter(file, name, pages), PrintAttributes.Builder().build())
            true
        } catch (_: RuntimeException) {
            false
        }
    }

    private class Adapter(private val file: File, private val name: String, private val pages: Int) : PrintDocumentAdapter() {
        override fun onLayout(
            old: PrintAttributes?,
            new: PrintAttributes,
            cancel: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            if (cancel?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder(name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(pages).build()
            // The PDF is the same on any paper; Android fits it.
            callback.onLayoutFinished(info, old == null)
        }

        override fun onWrite(ranges: Array<out PageRange>, target: ParcelFileDescriptor, cancel: CancellationSignal?, callback: WriteResultCallback) {
            thread {
                val done = try {
                    file.inputStream().use { from -> FileOutputStream(target.fileDescriptor).use { from.copyTo(it) } }
                    true
                } catch (_: IOException) {
                    false
                }
                when {
                    cancel?.isCanceled == true -> callback.onWriteCancelled()
                    done -> callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    else -> callback.onWriteFailed(null)
                }
            }
        }

        override fun onFinish() {
            file.delete()
        }
    }
}
